package com.practice.likelionhackathoncesco.domain.analysisreport.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.practice.likelionhackathoncesco.domain.analysisreport.dto.response.AnalysisReportResponse;
import com.practice.likelionhackathoncesco.domain.analysisreport.entity.AnalysisReport;
import com.practice.likelionhackathoncesco.domain.analysisreport.entity.PathName;
import com.practice.likelionhackathoncesco.domain.analysisreport.entity.ProcessingStatus;
import com.practice.likelionhackathoncesco.domain.analysisreport.repository.AnalysisReportRepository;
import com.practice.likelionhackathoncesco.domain.commonfile.service.FileService;
import com.practice.likelionhackathoncesco.infra.naverocr.dto.response.OcrResponse;
import com.practice.likelionhackathoncesco.infra.naverocr.service.NaverOcrService;
import com.practice.likelionhackathoncesco.infra.openai.client.GptApiClient;
import com.practice.likelionhackathoncesco.infra.openai.dto.request.GptAnalysisRequest;
import com.practice.likelionhackathoncesco.infra.openai.dto.request.GptSecRequest;
import com.practice.likelionhackathoncesco.infra.openai.dto.response.GptDeptResponse;
import com.practice.likelionhackathoncesco.infra.openai.dto.response.GptResponse;
import com.practice.likelionhackathoncesco.infra.openai.service.GptService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StopWatch;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisFlowService {

  private final GptService gptService;
  private final AnalysisReportService analysisReportService;
  private final FileService fileService;
  private final AnalysisReportRepository analysisReportRepository;
  private final GptApiClient gptApiClient;
  private final NaverOcrService naverOcrService;

  // 분석 리포트를 위한 등기부등본 S3 업로드 + DB 저장
  @Transactional
  public AnalysisReport uploadDocuments(
      PathName pathName, MultipartFile file, StopWatch stopWatch) {

    stopWatch.start("S3 업로드 + DB 저장 (트랜잭션-1: uploadDocuments)");
    AnalysisReport savedReport =
        fileService.uploadFile(
            pathName,
            file,
            () -> AnalysisReport.builder().processingStatus(ProcessingStatus.UPLOADED).build(),
            analysisReportRepository,
            null);
    stopWatch.stop();

    return savedReport;
  }

  public AnalysisReportResponse processAnalysisReport(
      Long reportId, GptAnalysisRequest gptAnalysisRequest, StopWatch stopWatch) {
    List<Map<String, String>> promptsForDept; // 근저당 프롬프트
    List<Map<String, String>> prompts; // 분석레포트 프롬프트

    // 1. Naver OCR 호출 (1회만 호출 후 재사용)
    stopWatch.start("OCR 호출");
    OcrResponse ocrResponse = naverOcrService.extractText(reportId);
    stopWatch.stop();

    // 근저당 총액을 알아내기 위한 프롬프트 생성
    try {
      promptsForDept = gptService.createPromptForDept(gptAnalysisRequest, ocrResponse);
    } catch (JsonProcessingException e) {
      e.printStackTrace();
      promptsForDept = new ArrayList<>();
    }

    // 지피티 작업 중으로 상태 업데이트 for 프론트
    analysisReportService.updateProcessingStatus(reportId, ProcessingStatus.GPT_PROCESSING);

    // 2. gpt-4o api 1차 호출로 근저당 총액 응답 받기
    stopWatch.start("GPT 1차 호출");
    String contentForDept = gptApiClient.callGptAPI(promptsForDept, String.valueOf(reportId));
    stopWatch.stop();

    // 근저당 총액 gpt 응답을 파싱하는 메소드
    GptDeptResponse gptDeptResponse = gptService.parseDeptResponse(contentForDept);
    log.info(
        "[AnalysisFlowService] gpt api에게 dept, dangerNum 응답 받은 후 파싱 완료: dept={}, dangerNum={}",
        gptDeptResponse.getDept(),
        gptDeptResponse.getDangerNum());

    // 3. 자체 알고리즘으로 안전지수 도출 (gpt 에게 전달할 값 세개)
    GptSecRequest gptSecRequest =
        analysisReportService.getGptSecRequest(gptAnalysisRequest, gptDeptResponse, reportId);

    // 4. gpt에게 필요한 정보 추가해서 최종 프롬프트 생성 (OCR 결과 재사용)
    try {
      prompts = gptService.createPrompt(gptAnalysisRequest, gptSecRequest, ocrResponse);
    } catch (JsonProcessingException e) {
      e.printStackTrace();
      prompts = new ArrayList<>();
    }

    // 5. gpt-4o api 2차 호출
    stopWatch.start("GPT 2차 호출");
    String content = gptApiClient.callGptAPI(prompts, String.valueOf(reportId));
    stopWatch.stop();

    // 응답 파싱
    GptResponse gptResponse = gptService.parseGptResponse(content);

    // 6. 분석 리포트 분석 후 DB 업데이트
    stopWatch.start("DB 저장 (트랜잭션-2: updateAnalysisReport)");
    AnalysisReportResponse analysisReportResponse =
        analysisReportService.updateAnalysisReport(gptResponse, gptSecRequest, reportId);
    stopWatch.stop();

    log.info("[성능] {}", stopWatch.prettyPrint());

    return analysisReportResponse;
  }
}
