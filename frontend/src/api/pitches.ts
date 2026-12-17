import { apiClient } from './client';
import type {
  CreatePitchPayload,
  OwnerPitchResponse,
  UpdatePitchPayload,
} from '../types/api';

export async function getOwnerPitches(venueId: number): Promise<OwnerPitchResponse[]> {
  const { data } = await apiClient.get<OwnerPitchResponse[]>(`/owner/venues/${venueId}/pitches`);
  return data;
}

export async function createOwnerPitch(
  venueId: number,
  payload: CreatePitchPayload,
): Promise<OwnerPitchResponse> {
  const { data } = await apiClient.post<OwnerPitchResponse>(
    `/owner/venues/${venueId}/pitches`,
    payload,
  );
  return data;
}

export async function updateOwnerPitch(
  venueId: number,
  pitchId: number,
  payload: UpdatePitchPayload,
): Promise<OwnerPitchResponse> {
  const { data } = await apiClient.put<OwnerPitchResponse>(
    `/owner/venues/${venueId}/pitches/${pitchId}`,
    payload,
  );
  return data;
}
