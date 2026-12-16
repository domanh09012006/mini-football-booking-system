import { apiClient } from './client';
import type {
  AvailabilityMockResult,
  AvailableSlotMock,
  PitchDto,
  PitchType,
  PriceRuleDto,
  PublicVenueResponse,
} from '../types/api';

export async function getPublicVenue(slug: string): Promise<PublicVenueResponse> {
  const { data } = await apiClient.get<PublicVenueResponse>(`/public/venues/${encodeURIComponent(slug)}`);
  return data;
}

export interface GetAvailabilityParams {
  slug: string;
  date: string;
  durationMin: number;
  pitchType: PitchType | 'ALL';
  pitches: PitchDto[];
  priceRules: PriceRuleDto[];
}

function getIsoWeekday(dateStr: string): number {
  const [y, m, d] = dateStr.split('-').map(Number);
  const day = new Date(Date.UTC(y, m - 1, d)).getUTCDay();
  return day === 0 ? 7 : day;
}

function parseHourMinute(raw: string, isEnd = false): number {
  if (isEnd && (raw.startsWith('00:00') || raw.startsWith('23:59') || raw.startsWith('24:00'))) {
    return 24 * 60;
  }
  const [hh, mm] = raw.split(':').map(Number);
  return (hh || 0) * 60 + (mm || 0);
}

function formatMinuteToHm(totalMinutes: number): string {
  const hh = Math.floor(totalMinutes / 60);
  const mm = totalMinutes % 60;
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
}

function estimateMockPrice(
  pitchType: PitchType,
  weekday: number,
  startMin: number,
  durationMin: number,
  rules: PriceRuleDto[],
): number {
  const matchingRule = rules.find((rule) => {
    if (rule.pitchType !== pitchType) return false;
    if (!rule.weekdays.includes(weekday)) return false;
    const ruleStart = parseHourMinute(rule.startTime, false);
    const ruleEnd = parseHourMinute(rule.endTime, true);
    return startMin >= ruleStart && startMin < ruleEnd;
  });

  if (matchingRule) {
    return Math.round((matchingRule.pricePerHour * durationMin) / 60);
  }

  const fallbackPerHour = pitchType === 'SEVEN' ? 600000 : pitchType === 'ELEVEN' ? 1200000 : 350000;
  return Math.round((fallbackPerHour * durationMin) / 60);
}

/**
 * TODO: Thay bản MOCK này bằng gọi API thật:
 *   const { data } = await apiClient.get(`/public/venues/${slug}/availability`, {
 *     params: { date, durationMin, pitchType: pitchType === 'ALL' ? undefined : pitchType },
 *   });
 */
export async function getAvailability(params: GetAvailabilityParams): Promise<AvailabilityMockResult> {
  // Mô phỏng độ trễ mạng nhẹ để kiểm tra trạng thái loading trên UI
  await new Promise((resolve) => setTimeout(resolve, 250));

  const weekday = getIsoWeekday(params.date);
  const filteredPitches = params.pitches.filter(
    (pitch) => pitch.active && (params.pitchType === 'ALL' || pitch.type === params.pitchType),
  );

  // Mô phỏng một vài khung giờ đã có người đặt để hiển thị trực quan
  const busyByPitchIndex: Record<number, number[]> = {
    0: [18 * 60, 19 * 60],
    1: [19 * 60, 20 * 60],
    2: [17 * 60 + 30, 18 * 60],
  };

  const pitches = filteredPitches.map((pitch, idx) => {
    const slots: AvailableSlotMock[] = [];
    const busyStarts = busyByPitchIndex[idx % 3] ?? [];
    for (let startMin = 6 * 60; startMin + params.durationMin <= 23 * 60; startMin += 60) {
      if (busyStarts.includes(startMin)) continue;
      const endMin = startMin + params.durationMin;
      slots.push({
        id: `${pitch.id}-${params.date}-${startMin}`,
        startTime: formatMinuteToHm(startMin),
        endTime: formatMinuteToHm(endMin),
        durationMin: params.durationMin,
        price: estimateMockPrice(pitch.type, weekday, startMin, params.durationMin, params.priceRules),
      });
    }
    return {
      pitchId: pitch.id,
      pitchName: pitch.name,
      pitchType: pitch.type,
      slots,
    };
  });

  return {
    date: params.date,
    durationMin: params.durationMin,
    isMock: true,
    pitches,
  };
}
