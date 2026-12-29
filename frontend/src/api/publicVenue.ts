import { apiClient } from './client';
import type {
  AvailabilityResponse,
  CreatePublicBookingPayload,
  CreatePublicBookingResponse,
  PitchType,
  PublicBookingDetailResponse,
  PublicVenueResponse,
} from '../types/api';

export async function getPublicVenue(slug: string): Promise<PublicVenueResponse> {
  const { data } = await apiClient.get<PublicVenueResponse>(`/public/venues/${encodeURIComponent(slug)}`);
  return data;
}

export interface GetPublicAvailabilityParams {
  slug: string;
  date: string;
  durationMin: number;
  pitchType?: PitchType;
}

export async function getPublicAvailability(
  params: GetPublicAvailabilityParams,
): Promise<AvailabilityResponse> {
  const { data } = await apiClient.get<AvailabilityResponse>(
    `/public/venues/${encodeURIComponent(params.slug)}/availability`,
    {
      params: {
        date: params.date,
        durationMin: params.durationMin,
        ...(params.pitchType ? { pitchType: params.pitchType } : {}),
      },
    },
  );
  return data;
}

export async function createPublicBooking(
  slug: string,
  payload: CreatePublicBookingPayload,
): Promise<CreatePublicBookingResponse> {
  const { data } = await apiClient.post<CreatePublicBookingResponse>(
    `/public/venues/${encodeURIComponent(slug)}/bookings`,
    payload,
  );
  return data;
}

export async function getPublicBookingByToken(
  cancelToken: string,
): Promise<PublicBookingDetailResponse> {
  const { data } = await apiClient.get<PublicBookingDetailResponse>(
    `/public/bookings/${encodeURIComponent(cancelToken)}`,
  );
  return data;
}

export async function cancelPublicBookingByToken(
  cancelToken: string,
): Promise<PublicBookingDetailResponse> {
  const { data } = await apiClient.post<PublicBookingDetailResponse>(
    `/public/bookings/${encodeURIComponent(cancelToken)}/cancel`,
  );
  return data;
}
