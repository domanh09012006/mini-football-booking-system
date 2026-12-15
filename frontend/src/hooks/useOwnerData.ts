import { useQuery } from '@tanstack/react-query';
import { getOwnerBookingsByDate, getOwnerVenues } from '../api/owner';

export function useOwnerVenues() {
  return useQuery({
    queryKey: ['owner-venues'],
    queryFn: getOwnerVenues,
  });
}

export function useOwnerBookings(venueId: number | undefined, date: string) {
  return useQuery({
    queryKey: ['owner-bookings', venueId, date],
    queryFn: () => getOwnerBookingsByDate(venueId!, date),
    enabled: Boolean(venueId && date),
  });
}
