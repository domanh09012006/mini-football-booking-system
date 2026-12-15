import { useQuery } from '@tanstack/react-query';
import { getAvailability, getPublicVenue } from '../api/publicVenue';
import type { PitchDto, PitchType, PriceRuleDto } from '../types/api';

export function usePublicVenue(slug: string | undefined) {
  return useQuery({
    queryKey: ['public-venue', slug],
    queryFn: () => getPublicVenue(slug!),
    enabled: Boolean(slug),
  });
}

export function useMockAvailability(params: {
  slug: string | undefined;
  date: string;
  durationMin: number;
  pitchType: PitchType | 'ALL';
  pitches: PitchDto[] | undefined;
  priceRules: PriceRuleDto[] | undefined;
}) {
  const { slug, date, durationMin, pitchType, pitches, priceRules } = params;
  return useQuery({
    queryKey: ['mock-availability', slug, date, durationMin, pitchType],
    queryFn: () =>
      getAvailability({
        slug: slug!,
        date,
        durationMin,
        pitchType,
        pitches: pitches ?? [],
        priceRules: priceRules ?? [],
      }),
    enabled: Boolean(slug && date && pitches),
  });
}
