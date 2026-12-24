import http from 'k6/http';
import { sleep, check } from 'k6';
import { Trend, Rate, Counter } from 'k6/metrics';

// 커스텀 메트릭
const analysisDuration = new Trend('analysis_duration', true);
const boardDuration    = new Trend('board_duration', true);
const boardFailRate    = new Rate('board_fail_rate');
const boardTimeouts    = new Counter('board_timeouts');

const BASE_URL       = __ENV.BASE_URL       || 'http://localhost:8080';
const ROAD_CODE      = __ENV.ROAD_CODE      || '4113510800';
const BUILDING_NUM   = __ENV.BUILDING_NUM   || '540';
const ANALYSIS_VUS   = parseInt(__ENV.ANALYSIS_VUS  || '10');
const BOARD_VUS      = parseInt(__ENV.BOARD_VUS     || '5');
const DURATION       = __ENV.DURATION       || '60s';

export const options = {
  scenarios: {
    // 분석 API: 커넥션 풀 고갈 주체
    analysis_requests: {
      executor: 'constant-vus',
      vus: ANALYSIS_VUS,
      duration: DURATION,
      exec: 'analysisScenario',
    },
    // 게시판 조회: 커넥션 고갈 피해 측정 대상
    board_requests: {
      executor: 'constant-vus',
      vus: BOARD_VUS,
      duration: DURATION,
      exec: 'boardScenario',
    },
  },
  thresholds: {
    // 게시판은 정상 상황에서 300ms 이내여야 함 → 초과 시 임계 초과로 기록
    'board_duration': ['p(95)<300'],
    // 게시판 실패율 0% 여야 정상
    'board_fail_rate': ['rate<0.01'],
  },
};

const PDF = open('./sample.pdf', 'b');

// ── 분석 API 시나리오 ──────────────────────────────────────────────
export function analysisScenario() {
  const payload = {
    file:          http.file(PDF, 'sample.pdf', 'application/pdf'),
    isMonthlyRent: '1',
    deposit:       '50000000',
    monthlyRent:   '500000',
    detailAddress: '101동 101호',
    isExample:     '1',
  };

  const res = http.post(`${BASE_URL}/api/analysis-reports/analysis-result`, payload, {
    timeout: '30s',
  });

  analysisDuration.add(res.timings.duration);

  check(res, { 'analysis 2xx': (r) => r.status >= 200 && r.status < 300 });
}

// ── 게시판 조회 시나리오 ───────────────────────────────────────────
export function boardScenario() {
  const res = http.get(
    `${BASE_URL}/api/v1/posts/${ROAD_CODE}/${BUILDING_NUM}?sort=latest&size=20`,
    { timeout: '5s' },
  );

  boardDuration.add(res.timings.duration);

  const failed = res.status !== 200;
  boardFailRate.add(failed);

  if (res.status === 0 || res.timings.duration >= 5000) {
    boardTimeouts.add(1);
  }

  check(res, { 'board 200': (r) => r.status === 200 });

  sleep(0.5);
}
