import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { parseApiError } from '../api/client';
import {
  cancelPublicBookingByToken,
  createPublicBooking,
  getPublicAvailability,
  getPublicBookingByToken,
  getPublicVenue,
} from '../api/publicVenue';
import type { CreatePublicBookingPayload, PitchType } from '../types/api';

function shouldRetryPublicQuery(failureCount: number, error: unknown): boolean {
  const status = parseApiError(error).status;
  if (status === 429 || status === 503 || status === 404 || status === 400) {
    return false;
  }
  return failureCount < 1;
}

export function usePublicVenue(slug: string | undefined) {
  return useQuery({
    queryKey: ['public-venue', slug],
    queryFn: () => getPublicVenue(slug!),
    enabled: Boolean(slug),
    retry: shouldRetryPublicQuery,
  });
}

export function usePublicAvailability(params: {
  slug: string | undefined;
  date: string;
  durationMin: number;
  pitchType?: PitchType;
  enabled?: boolean;
  refetchOnWindowFocus?: boolean;
}) {
  const {
    slug,
    date,
    durationMin,
    pitchType,
    enabled = true,
    refetchOnWindowFocus = true,
  } = params;
  return useQuery({
    queryKey: ['public-availability', slug, date, durationMin, pitchType ?? 'ALL'],
    queryFn: () =>
      getPublicAvailability({
        slug: slug!,
        date,
        durationMin,
        pitchType,
      }),
    enabled: Boolean(slug && date && durationMin && enabled),
    refetchOnWindowFocus,
    retry: shouldRetryPublicQuery,
    staleTime: 0,
  });
}

export function useCreatePublicBooking(slug: string | undefined) {
  return useMutation({
    mutationFn: (payload: CreatePublicBookingPayload) => createPublicBooking(slug!, payload),
  });
}

export function usePublicBookingDetail(cancelToken: string | undefined) {
  return useQuery({
    queryKey: ['public-booking', cancelToken],
    queryFn: () => getPublicBookingByToken(cancelToken!),
    enabled: Boolean(cancelToken),
    retry: false,
  });
}

export function useCancelPublicBooking(cancelToken: string | undefined) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => cancelPublicBookingByToken(cancelToken!),
    onSuccess: (updated) => {
      queryClient.setQueryData(['public-booking', cancelToken], updated);
      void queryClient.invalidateQueries({ queryKey: ['public-availability'] });
    },
  });
}
