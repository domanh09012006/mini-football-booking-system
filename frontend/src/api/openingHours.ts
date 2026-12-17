import { apiClient } from './client';
import type { OwnerOpeningHourItem } from '../types/api';

export async function getOwnerOpeningHours(venueId: number): Promise<OwnerOpeningHourItem[]> {
  const { data } = await apiClient.get<OwnerOpeningHourItem[]>(
    `/owner/venues/${venueId}/opening-hours`,
  );
  return data;
}

export async function updateOwnerOpeningHours(
  venueId: number,
  items: OwnerOpeningHourItem[],
): Promise<OwnerOpeningHourItem[]> {
  const { data } = await apiClient.put<OwnerOpeningHourItem[]>(
    `/owner/venues/${venueId}/opening-hours`,
    items,
  );
  return data;
}
