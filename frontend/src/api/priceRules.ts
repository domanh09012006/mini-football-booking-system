import { apiClient } from './client';
import type {
  PitchType,
  PriceCoverageResponse,
  PriceQuoteResponse,
  PriceRuleResponse,
  SavePriceRulePayload,
} from '../types/api';

export async function getOwnerPriceRules(venueId: number): Promise<PriceRuleResponse[]> {
  const { data } = await apiClient.get<PriceRuleResponse[]>(
    `/owner/venues/${venueId}/price-rules`,
  );
  return data;
}

export async function createOwnerPriceRule(
  venueId: number,
  payload: SavePriceRulePayload,
): Promise<PriceRuleResponse> {
  const { data } = await apiClient.post<PriceRuleResponse>(
    `/owner/venues/${venueId}/price-rules`,
    payload,
  );
  return data;
}

export async function updateOwnerPriceRule(
  venueId: number,
  ruleId: number,
  payload: SavePriceRulePayload,
): Promise<PriceRuleResponse> {
  const { data } = await apiClient.put<PriceRuleResponse>(
    `/owner/venues/${venueId}/price-rules/${ruleId}`,
    payload,
  );
  return data;
}

export async function deleteOwnerPriceRule(venueId: number, ruleId: number): Promise<void> {
  await apiClient.delete(`/owner/venues/${venueId}/price-rules/${ruleId}`);
}

export async function getOwnerPriceCoverage(venueId: number): Promise<PriceCoverageResponse> {
  const { data } = await apiClient.get<PriceCoverageResponse>(
    `/owner/venues/${venueId}/price-rules/coverage`,
  );
  return data;
}

export interface PriceQuoteParams {
  pitchType: PitchType;
  date: string;
  startTime: string;
  durationMin: number;
}

export async function getOwnerPriceQuote(
  venueId: number,
  params: PriceQuoteParams,
): Promise<PriceQuoteResponse> {
  const { data } = await apiClient.get<PriceQuoteResponse>(
    `/owner/venues/${venueId}/price-quote`,
    { params },
  );
  return data;
}
