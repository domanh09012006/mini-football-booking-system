import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { getOwnerVenues } from '../api/owner';
import type { VenueResponse } from '../types/api';
import { useAuth } from './useAuth';

export const OWNER_VENUES_QUERY_KEY = ['owner-venues'] as const;
const SELECTED_VENUE_ID_KEY = 'sanbong_selected_venue_id';

interface VenueContextValue {
  venues: VenueResponse[];
  currentVenue: VenueResponse | null;
  selectVenue: (venueId: number) => void;
  upsertVenueInCache: (venue: VenueResponse, selectIt?: boolean) => void;
  isLoading: boolean;
  isFetching: boolean;
  isError: boolean;
  error: unknown;
  refetch: () => void;
}

const VenueContext = createContext<VenueContextValue | null>(null);

function readStoredVenueId(): number | null {
  const raw = localStorage.getItem(SELECTED_VENUE_ID_KEY);
  if (!raw) return null;
  const parsed = Number(raw);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
}

export function VenueProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const queryClient = useQueryClient();
  const [selectedVenueId, setSelectedVenueId] = useState<number | null>(() => readStoredVenueId());

  const venuesQuery = useQuery({
    queryKey: OWNER_VENUES_QUERY_KEY,
    queryFn: getOwnerVenues,
    enabled: isAuthenticated,
  });

  const venues = venuesQuery.data ?? [];

  useEffect(() => {
    if (!isAuthenticated) {
      localStorage.removeItem(SELECTED_VENUE_ID_KEY);
      setSelectedVenueId(null);
    }
  }, [isAuthenticated]);

  const currentVenue = useMemo<VenueResponse | null>(() => {
    if (venues.length === 0) return null;
    if (selectedVenueId !== null) {
      const matched = venues.find((v) => v.id === selectedVenueId);
      if (matched) return matched;
    }
    return venues[0];
  }, [venues, selectedVenueId]);

  useEffect(() => {
    if (!isAuthenticated || venuesQuery.isLoading || venuesQuery.isError) return;
    if (currentVenue) {
      localStorage.setItem(SELECTED_VENUE_ID_KEY, String(currentVenue.id));
      if (selectedVenueId !== currentVenue.id) {
        setSelectedVenueId(currentVenue.id);
      }
    } else if (selectedVenueId !== null) {
      localStorage.removeItem(SELECTED_VENUE_ID_KEY);
      setSelectedVenueId(null);
    }
  }, [isAuthenticated, venuesQuery.isLoading, venuesQuery.isError, currentVenue, selectedVenueId]);

  const selectVenue = useCallback((venueId: number) => {
    localStorage.setItem(SELECTED_VENUE_ID_KEY, String(venueId));
    setSelectedVenueId(venueId);
  }, []);

  const upsertVenueInCache = useCallback(
    (venue: VenueResponse, selectIt = false) => {
      queryClient.setQueryData<VenueResponse[]>(OWNER_VENUES_QUERY_KEY, (existing) => {
        const list = existing ?? [];
        const idx = list.findIndex((item) => item.id === venue.id);
        if (idx >= 0) {
          const updated = [...list];
          updated[idx] = venue;
          return updated;
        }
        return [...list, venue];
      });
      if (selectIt) {
        localStorage.setItem(SELECTED_VENUE_ID_KEY, String(venue.id));
        setSelectedVenueId(venue.id);
      }
    },
    [queryClient],
  );

  const refetch = useCallback(() => {
    void venuesQuery.refetch();
  }, [venuesQuery]);

  const value = useMemo<VenueContextValue>(
    () => ({
      venues,
      currentVenue,
      selectVenue,
      upsertVenueInCache,
      isLoading: isAuthenticated && venuesQuery.isLoading,
      isFetching: venuesQuery.isFetching,
      isError: venuesQuery.isError,
      error: venuesQuery.error,
      refetch,
    }),
    [
      venues,
      currentVenue,
      selectVenue,
      upsertVenueInCache,
      isAuthenticated,
      venuesQuery.isLoading,
      venuesQuery.isFetching,
      venuesQuery.isError,
      venuesQuery.error,
      refetch,
    ],
  );

  return <VenueContext.Provider value={value}>{children}</VenueContext.Provider>;
}

export function useCurrentVenue(): VenueContextValue {
  const ctx = useContext(VenueContext);
  if (!ctx) {
    throw new Error('useCurrentVenue must be used within VenueProvider');
  }
  return ctx;
}
