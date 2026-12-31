export type Role = 'OWNER' | 'ADMIN';
export type PitchType = 'FIVE' | 'SEVEN' | 'ELEVEN';
export type BookingStatus = 'CONFIRMED' | 'CANCELLED' | 'COMPLETED' | 'NO_SHOW';
export type BookingSource = 'ONLINE' | 'PHONE' | 'AI';

export interface UserSummary {
  id: number;
  email: string;
  role: Role;
  phone: string | null;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserSummary;
}

export interface PitchDto {
  id: number;
  name: string;
  type: PitchType;
  active: boolean;
}

export interface OpeningHourDto {
  weekday: number;
  openTime: string;
  closeTime: string;
}

export interface PriceRuleDto {
  id: number;
  pitchType: PitchType;
  weekdays: number[];
  startTime: string;
  endTime: string;
  pricePerHour: number;
  label: string | null;
}

/**
 * Matches backend VenueResponse (owner-scoped endpoints; intentionally excludes ownerId).
 */
export interface VenueResponse {
  id: number;
  name: string;
  slug: string;
  address: string | null;
  phone: string | null;
  timezone: string;
  slotStepMin: number;
  minNoticeMin: number;
  maxAdvanceDays: number;
  cancelBeforeHours: number;
  maxPendingPerPhone: number;
  createdAt: string;
}

/**
 * Matches backend PublicVenueResponse (public /api/public/venues/{slug}; excludes ownerId).
 */
export interface PublicVenueResponse {
  id: number;
  name: string;
  slug: string;
  address: string | null;
  phone: string | null;
  timezone: string;
  slotStepMin: number;
  minNoticeMin: number;
  maxAdvanceDays: number;
  cancelBeforeHours: number;
  maxPendingPerPhone: number;
  pitches: PitchDto[];
  openingHours: OpeningHourDto[];
  priceRules: PriceRuleDto[];
}

export type SlugUnavailableReason = 'TAKEN' | 'RESERVED' | 'INVALID';

export interface SlugAvailabilityResponse {
  available: boolean;
  reason?: SlugUnavailableReason;
}

export interface CreateVenuePayload {
  name: string;
  slug: string;
  address: string;
  phone: string;
  slotStepMin?: number;
  minNoticeMin?: number;
  maxAdvanceDays?: number;
  cancelBeforeHours?: number;
  maxPendingPerPhone?: number;
}

export interface UpdateVenuePayload {
  name: string;
  address: string;
  phone: string;
  slotStepMin?: number;
  minNoticeMin?: number;
  maxAdvanceDays?: number;
  cancelBeforeHours?: number;
  maxPendingPerPhone?: number;
}

export interface OwnerBookingDto {
  id: number;
  venueId: number;
  pitchId: number;
  pitchName: string;
  pitchType: PitchType;
  customerName: string;
  phone: string;
  teamName: string | null;
  startAt: string;
  endAt: string;
  price: number;
  status: BookingStatus;
  source: BookingSource;
  seenByOwner: boolean;
  createdAt: string;
  startTime: string;
  endTime: string;
  seen: boolean;
}

export interface UnseenBookingCountResponse {
  count: number;
  since: string | null;
}

export interface UpdateBookingStatusPayload {
  status: BookingStatus;
}

export interface CreateManualBookingPayload {
  pitchId: number;
  startAt: string;
  durationMin: number;
  customerName: string;
  phone: string;
  teamName?: string | null;
}

export interface CreateManualBookingResponse {
  id: number;
  cancelToken: string;
  pitchId: number;
  pitchName: string;
  startAt: string;
  endAt: string;
  startTime: string;
  endTime: string;
  price: number;
  status: BookingStatus;
  source: BookingSource;
}

export interface AvailabilityVenueSummary {
  name: string;
  slug: string;
  timezone: string;
  slotStepMin: number;
}

export interface AvailableSlot {
  startTime: string;
  endTime: string;
  startAt: string;
  endAt: string;
  price: number;
}

export interface PitchAvailability {
  pitchId: number;
  name: string;
  type: PitchType;
  slots: AvailableSlot[];
}

export interface AvailabilityResponse {
  venue: AvailabilityVenueSummary;
  date: string;
  durationMin: number;
  pitches: PitchAvailability[];
}

export interface CreatePublicBookingPayload {
  pitchId: number;
  startAt: string;
  durationMin: number;
  customerName: string;
  phone: string;
  teamName?: string | null;
}

export interface CreatePublicBookingResponse {
  cancelToken: string;
  status: BookingStatus;
  venue: {
    name: string;
    slug: string;
  };
  pitch: {
    name: string;
    type: PitchType;
  };
  startTime: string;
  endTime: string;
  startAt: string;
  endAt: string;
  durationMin: number;
  price: number;
  customerName: string;
  teamName: string | null;
  cancelDeadline: string;
}

export type CancelBlockedReason = 'ALREADY_CANCELLED' | 'DEADLINE_PASSED' | 'NOT_CANCELLABLE';

export interface PublicBookingDetailResponse {
  status: BookingStatus;
  venue: {
    name: string;
    address: string | null;
    phone: string | null;
    slug: string;
  };
  pitch: {
    name: string;
    type: PitchType;
  };
  startTime: string;
  endTime: string;
  startAt: string;
  endAt: string;
  durationMin: number;
  price: number;
  customerName: string;
  teamName: string | null;
  cancelDeadline: string;
  canCancel: boolean;
  cancelBlockedReason: CancelBlockedReason | null;
}

export interface OwnerPitchResponse {
  id: number;
  name: string;
  type: PitchType;
  active: boolean;
  upcomingBookings: number;
}

export interface CreatePitchPayload {
  name: string;
  type: PitchType;
}

export interface UpdatePitchPayload {
  name: string;
  type: PitchType;
  active: boolean;
}

export interface OwnerOpeningHourItem {
  weekday: number;
  closed: boolean;
  openTime: string | null;
  closeTime: string | null;
}

export interface ClosureResponse {
  id: number;
  pitchId: number;
  pitchName: string;
  startAt: string;
  endAt: string;
  reason: string | null;
}

export interface CreateClosurePayload {
  pitchIds: number[];
  startAt: string;
  endAt: string;
  reason?: string | null;
}

export interface PitchBookingConflict {
  pitchId: number;
  pitchName: string;
  count: number;
}

export interface CreateClosuresResponse {
  closures: ClosureResponse[];
  conflictingBookings: PitchBookingConflict[];
  totalConflictingBookings: number;
}

export interface PriceRuleResponse {
  id: number;
  pitchType: PitchType;
  weekdays: number[];
  startTime: string;
  endTime: string;
  pricePerHour: number;
  label: string | null;
}

export interface SavePriceRulePayload {
  pitchType: PitchType;
  weekdays: number[];
  startTime: string;
  endTime: string;
  pricePerHour: number;
  label?: string | null;
}

export interface PriceRuleConflictDetail {
  id: number;
  pitchType: PitchType;
  commonWeekdays: number[];
  startTime: string;
  endTime: string;
  label: string | null;
}

export interface CoverageGap {
  pitchType: PitchType;
  weekday: number;
  from: string;
  to: string;
}

export interface PriceCoverageResponse {
  complete: boolean;
  gaps: CoverageGap[];
  notes: string[];
}

export interface PriceSegment {
  from: string;
  to: string;
  minutes: number;
  pricePerHour: number;
  label: string | null;
  amount: number;
}

export interface TimeGap {
  from: string;
  to: string;
}

export interface PriceQuoteResponse {
  priceAvailable: boolean;
  total: number | null;
  segments: PriceSegment[];
  missing: TimeGap[];
}

export interface ProblemDetailError {
  status?: number;
  title?: string;
  detail?: string;
  errors?: Record<string, string>;
  conflict?: PriceRuleConflictDetail;
  venuePhone?: string;
  retryAfterSeconds?: number;
}
