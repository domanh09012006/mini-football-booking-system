import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { parseApiError } from '../api/client';
import {
  createOwnerClosures,
  deleteOwnerClosure,
  getOwnerClosures,
} from '../api/closures';
import { getOwnerOpeningHours, updateOwnerOpeningHours } from '../api/openingHours';
import {
  createOwnerManualBooking,
  getOwnerBookingsByDate,
  getOwnerUnseenBookingCount,
  getOwnerVenues,
  markOwnerBookingSeen,
  updateOwnerBookingStatus,
} from '../api/owner';
import { createOwnerPitch, getOwnerPitches, updateOwnerPitch } from '../api/pitches';
import {
  createOwnerPriceRule,
  deleteOwnerPriceRule,
  getOwnerPriceCoverage,
  getOwnerPriceQuote,
  getOwnerPriceRules,
  updateOwnerPriceRule,
  type PriceQuoteParams,
} from '../api/priceRules';
import type {
  BookingStatus,
  CreateClosurePayload,
  CreateManualBookingPayload,
  CreatePitchPayload,
  OwnerBookingDto,
  OwnerOpeningHourItem,
  SavePriceRulePayload,
  UpdatePitchPayload,
} from '../types/api';

export const ownerQueryKeys = {
  venues: ['owner-venues'] as const,
  bookingsAll: (venueId: number | undefined) => ['owner-bookings', venueId] as const,
  bookings: (venueId: number | undefined, date: string) => ['owner-bookings', venueId, date] as const,
  unseenCount: (venueId: number | undefined) => ['owner-bookings-unseen', venueId] as const,
  pitches: (venueId: number | undefined) => ['owner-pitches', venueId] as const,
  openingHours: (venueId: number | undefined) => ['owner-opening-hours', venueId] as const,
  closures: (venueId: number | undefined, includePast?: boolean) =>
    includePast === undefined
      ? (['owner-closures', venueId] as const)
      : (['owner-closures', venueId, includePast] as const),
  priceRules: (venueId: number | undefined) => ['owner-price-rules', venueId] as const,
  priceCoverage: (venueId: number | undefined) => ['owner-price-coverage', venueId] as const,
  priceQuote: (venueId: number | undefined, params?: PriceQuoteParams) =>
    params
      ? (['owner-price-quote', venueId, params.pitchType, params.date, params.startTime, params.durationMin] as const)
      : (['owner-price-quote', venueId] as const),
};

function shouldRetryOwnerQuery(failureCount: number, error: unknown): boolean {
  const status = parseApiError(error).status;
  if (status === 429 || status === 503 || status === 401 || status === 403 || status === 404) {
    return false;
  }
  return failureCount < 1;
}

export function useOwnerVenues() {
  return useQuery({
    queryKey: ownerQueryKeys.venues,
    queryFn: getOwnerVenues,
    retry: shouldRetryOwnerQuery,
  });
}

export function useOwnerBookings(venueId: number | undefined, date: string) {
  return useQuery({
    queryKey: ownerQueryKeys.bookings(venueId, date),
    queryFn: () => getOwnerBookingsByDate(venueId!, date),
    enabled: Boolean(venueId && date),
    retry: shouldRetryOwnerQuery,
    refetchInterval: (query) => (query.state.status === 'error' ? false : 30_000),
    refetchOnWindowFocus: true,
  });
}

export function useOwnerUnseenBookingCount(venueId: number | undefined) {
  return useQuery({
    queryKey: ownerQueryKeys.unseenCount(venueId),
    queryFn: () => getOwnerUnseenBookingCount(venueId!),
    enabled: Boolean(venueId),
    retry: shouldRetryOwnerQuery,
    refetchInterval: (query) => (query.state.status === 'error' ? false : 30_000),
    refetchOnWindowFocus: true,
  });
}

export function useUpdateBookingStatus(
  venueId: number | undefined,
  date: string,
  venueSlug?: string,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ bookingId, status }: { bookingId: number; status: BookingStatus }) =>
      updateOwnerBookingStatus(bookingId, status),
    onSuccess: (updated) => {
      if (venueId !== undefined && date) {
        queryClient.setQueryData<OwnerBookingDto[]>(
          ownerQueryKeys.bookings(venueId, date),
          (old) => old?.map((item) => (item.id === updated.id ? updated : item)),
        );
      }
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.bookingsAll(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.unseenCount(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.pitches(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-availability', venueSlug] });
      }
    },
  });
}

export function useMarkBookingSeen(venueId: number | undefined, date: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (bookingId: number) => markOwnerBookingSeen(bookingId),
    onSuccess: (_, bookingId) => {
      if (venueId !== undefined && date) {
        queryClient.setQueryData<OwnerBookingDto[]>(
          ownerQueryKeys.bookings(venueId, date),
          (old) =>
            old?.map((item) =>
              item.id === bookingId ? { ...item, seen: true, seenByOwner: true } : item,
            ),
        );
      }
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.unseenCount(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.bookings(venueId, date) });
    },
  });
}

export function useCreateManualBooking(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateManualBookingPayload) =>
      createOwnerManualBooking(venueId!, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.bookingsAll(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.unseenCount(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.pitches(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-availability', venueSlug] });
      }
    },
  });
}

export function useOwnerPitches(venueId: number | undefined) {
  return useQuery({
    queryKey: ownerQueryKeys.pitches(venueId),
    queryFn: () => getOwnerPitches(venueId!),
    enabled: Boolean(venueId),
  });
}

export function useCreatePitch(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreatePitchPayload) => createOwnerPitch(venueId!, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.pitches(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}

export function useUpdatePitch(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ pitchId, payload }: { pitchId: number; payload: UpdatePitchPayload }) =>
      updateOwnerPitch(venueId!, pitchId, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.pitches(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}

export function useOwnerOpeningHours(venueId: number | undefined) {
  return useQuery({
    queryKey: ownerQueryKeys.openingHours(venueId),
    queryFn: () => getOwnerOpeningHours(venueId!),
    enabled: Boolean(venueId),
  });
}

export function useUpdateOpeningHours(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (items: OwnerOpeningHourItem[]) => updateOwnerOpeningHours(venueId!, items),
    onSuccess: (updated) => {
      queryClient.setQueryData(ownerQueryKeys.openingHours(venueId), updated);
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}

export function useOwnerClosures(venueId: number | undefined, includePast = false) {
  return useQuery({
    queryKey: ownerQueryKeys.closures(venueId, includePast),
    queryFn: () => getOwnerClosures(venueId!, includePast),
    enabled: Boolean(venueId),
  });
}

export function useCreateClosures(venueId: number | undefined) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateClosurePayload) => createOwnerClosures(venueId!, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.closures(venueId) });
    },
  });
}

export function useDeleteClosure(venueId: number | undefined) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (closureId: number) => deleteOwnerClosure(venueId!, closureId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.closures(venueId) });
    },
  });
}

export function useOwnerPriceRules(venueId: number | undefined) {
  return useQuery({
    queryKey: ownerQueryKeys.priceRules(venueId),
    queryFn: () => getOwnerPriceRules(venueId!),
    enabled: Boolean(venueId),
  });
}

export function useOwnerPriceCoverage(venueId: number | undefined) {
  return useQuery({
    queryKey: ownerQueryKeys.priceCoverage(venueId),
    queryFn: () => getOwnerPriceCoverage(venueId!),
    enabled: Boolean(venueId),
  });
}

export function useOwnerPriceQuote(
  venueId: number | undefined,
  params: PriceQuoteParams | null,
) {
  return useQuery({
    queryKey: ownerQueryKeys.priceQuote(venueId, params ?? undefined),
    queryFn: () => getOwnerPriceQuote(venueId!, params!),
    enabled: Boolean(venueId && params && params.date && params.startTime && params.durationMin),
  });
}

export function useCreatePriceRule(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: SavePriceRulePayload) => createOwnerPriceRule(venueId!, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceRules(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceQuote(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}

export function useUpdatePriceRule(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ ruleId, payload }: { ruleId: number; payload: SavePriceRulePayload }) =>
      updateOwnerPriceRule(venueId!, ruleId, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceRules(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceQuote(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}

export function useDeletePriceRule(venueId: number | undefined, venueSlug?: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (ruleId: number) => deleteOwnerPriceRule(venueId!, ruleId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceRules(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceCoverage(venueId) });
      void queryClient.invalidateQueries({ queryKey: ownerQueryKeys.priceQuote(venueId) });
      if (venueSlug) {
        void queryClient.invalidateQueries({ queryKey: ['public-venue', venueSlug] });
      }
    },
  });
}
