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
}

export interface AvailableSlotMock {
  id: string;
  startTime: string;
  endTime: string;
  durationMin: number;
  price: number;
}

export interface PitchAvailabilityMock {
  pitchId: number;
  pitchName: string;
  pitchType: PitchType;
  slots: AvailableSlotMock[];
}

export interface AvailabilityMockResult {
  date: string;
  durationMin: number;
  isMock: true;
  pitches: PitchAvailabilityMock[];
}

export interface SimulatedBookingConfirmation {
  mockCode: string;
  venueName: string;
  venuePhone: string | null;
  pitchName: string;
  pitchType: PitchType;
  date: string;
  startTime: string;
  endTime: string;
  durationMin: number;
  price: number;
  customerName: string;
  phone: string;
  teamName: string;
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
}
