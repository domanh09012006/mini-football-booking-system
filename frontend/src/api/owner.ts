import { apiClient } from './client';
import type { OwnerBookingDto, VenueDto } from '../types/api';

export async function getOwnerVenues(): Promise<VenueDto[]> {
  const { data } = await apiClient.get<VenueDto[]>('/owner/venues');
  return data;
}

export async function getOwnerBookingsByDate(venueId: number, date: string): Promise<OwnerBookingDto[]> {
  const { data } = await apiClient.get<OwnerBookingDto[]>(`/owner/venues/${venueId}/bookings`, {
    params: { date },
  });
  return data;
}
