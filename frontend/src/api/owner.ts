import { apiClient } from './client';
import type {
  BookingStatus,
  CreateManualBookingPayload,
  CreateManualBookingResponse,
  CreateVenuePayload,
  OwnerBookingDto,
  SlugAvailabilityResponse,
  UnseenBookingCountResponse,
  UpdateVenuePayload,
  VenueResponse,
} from '../types/api';

export async function getOwnerVenues(): Promise<VenueResponse[]> {
  const { data } = await apiClient.get<VenueResponse[]>('/owner/venues');
  return data;
}

export async function getOwnerVenueById(id: number): Promise<VenueResponse> {
  const { data } = await apiClient.get<VenueResponse>(`/owner/venues/${id}`);
  return data;
}

export async function createOwnerVenue(payload: CreateVenuePayload): Promise<VenueResponse> {
  const { data } = await apiClient.post<VenueResponse>('/owner/venues', payload);
  return data;
}

export async function updateOwnerVenue(id: number, payload: UpdateVenuePayload): Promise<VenueResponse> {
  const { data } = await apiClient.put<VenueResponse>(`/owner/venues/${id}`, payload);
  return data;
}

export async function checkSlugAvailable(slug: string): Promise<SlugAvailabilityResponse> {
  const { data } = await apiClient.get<SlugAvailabilityResponse>('/owner/venues/slug-available', {
    params: { slug },
  });
  return data;
}

export async function getOwnerBookingsByDate(venueId: number, date: string): Promise<OwnerBookingDto[]> {
  const { data } = await apiClient.get<OwnerBookingDto[]>(`/owner/venues/${venueId}/bookings`, {
    params: { date },
  });
  return data;
}

export async function getOwnerUnseenBookingCount(venueId: number): Promise<UnseenBookingCountResponse> {
  const { data } = await apiClient.get<UnseenBookingCountResponse>(
    `/owner/venues/${venueId}/bookings/unseen-count`,
  );
  return data;
}

export async function updateOwnerBookingStatus(
  bookingId: number,
  status: BookingStatus,
): Promise<OwnerBookingDto> {
  const { data } = await apiClient.patch<OwnerBookingDto>(`/owner/bookings/${bookingId}/status`, {
    status,
  });
  return data;
}

export async function markOwnerBookingSeen(bookingId: number): Promise<void> {
  await apiClient.post(`/owner/bookings/${bookingId}/seen`);
}

export async function createOwnerManualBooking(
  venueId: number,
  payload: CreateManualBookingPayload,
): Promise<CreateManualBookingResponse> {
  const { data } = await apiClient.post<CreateManualBookingResponse>(
    `/owner/venues/${venueId}/bookings`,
    payload,
  );
  return data;
}
