import { apiClient } from './client';
import type {
  ClosureResponse,
  CreateClosurePayload,
  CreateClosuresResponse,
} from '../types/api';

export async function getOwnerClosures(
  venueId: number,
  includePast = false,
): Promise<ClosureResponse[]> {
  const { data } = await apiClient.get<ClosureResponse[]>(`/owner/venues/${venueId}/closures`, {
    params: { includePast },
  });
  return data;
}

export async function createOwnerClosures(
  venueId: number,
  payload: CreateClosurePayload,
): Promise<CreateClosuresResponse> {
  const { data } = await apiClient.post<CreateClosuresResponse>(
    `/owner/venues/${venueId}/closures`,
    payload,
  );
  return data;
}

export async function deleteOwnerClosure(venueId: number, closureId: number): Promise<void> {
  await apiClient.delete(`/owner/venues/${venueId}/closures/${closureId}`);
}
