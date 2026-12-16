import { useMemo, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { extractApiErrorMessage } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { PriceRulesTable } from '../components/PriceRulesTable';
import { useMockAvailability, usePublicVenue } from '../hooks/usePublicVenue';
import type {
  AvailableSlotMock,
  PitchAvailabilityMock,
  PitchType,
  SimulatedBookingConfirmation,
} from '../types/api';
import {
  formatDisplayDate,
  formatPitchType,
  formatTimeHm,
  formatVnd,
  formatWeekdayFull,
  getLocalDateString,
} from '../utils/format';

interface SelectedSlot {
  pitch: PitchAvailabilityMock;
  slot: AvailableSlotMock;
}

export function PublicVenuePage() {
  const { slug } = useParams<{ slug: string }>();
  const today = useMemo(() => getLocalDateString(0), []);
  const [date, setDate] = useState(today);
  const [pitchType, setPitchType] = useState<PitchType | 'ALL'>('ALL');
  const [durationMin, setDurationMin] = useState<number>(60);

  const [selected, setSelected] = useState<SelectedSlot | null>(null);
  const [customerName, setCustomerName] = useState('');
  const [phone, setPhone] = useState('');
  const [teamName, setTeamName] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [confirmation, setConfirmation] = useState<SimulatedBookingConfirmation | null>(null);

  const venueQuery = usePublicVenue(slug);
  const venue = venueQuery.data;

  const maxDate = useMemo(() => {
    const days = venue?.maxAdvanceDays ?? 30;
    return getLocalDateString(days);
  }, [venue?.maxAdvanceDays]);

  const availabilityQuery = useMockAvailability({
    slug,
    date,
    durationMin,
    pitchType,
    pitches: venue?.pitches,
    priceRules: venue?.priceRules,
  });

  const handleSelectSlot = (pitch: PitchAvailabilityMock, slot: AvailableSlotMock) => {
    setSelected({ pitch, slot });
    setConfirmation(null);
    setFormError(null);
  };

  const handleConfirmMock = (e: FormEvent) => {
    e.preventDefault();
    if (!selected || !venue) return;

    const trimmedName = customerName.trim();
    const trimmedPhone = phone.trim();
    if (!trimmedName) {
      setFormError('Vui lòng nhập họ tên người đặt.');
      return;
    }
    if (!/^[0-9+\s.-]{8,15}$/.test(trimmedPhone)) {
      setFormError('Vui lòng nhập số điện thoại hợp lệ.');
      return;
    }

    setFormError(null);
    setConfirmation({
      mockCode: `MOCK-${Math.random().toString(36).slice(2, 8).toUpperCase()}`,
      venueName: venue.name,
      venuePhone: venue.phone,
      pitchName: selected.pitch.pitchName,
      pitchType: selected.pitch.pitchType,
      date,
      startTime: selected.slot.startTime,
      endTime: selected.slot.endTime,
      durationMin: selected.slot.durationMin,
      price: selected.slot.price,
      customerName: trimmedName,
      phone: trimmedPhone,
      teamName: teamName.trim(),
    });
    setSelected(null);
  };

  const handleResetFlow = () => {
    setConfirmation(null);
    setSelected(null);
    setCustomerName('');
    setPhone('');
    setTeamName('');
    setFormError(null);
  };

  if (venueQuery.isLoading) {
    return (
      <div className="min-h-screen bg-slate-50 px-4 py-10">
        <LoadingSpinner label="Đang tải thông tin cụm sân..." />
      </div>
    );
  }

  if (venueQuery.isError || !venue) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-10">
        <ErrorBanner
          title="Không thể tải thông tin cụm sân"
          message={extractApiErrorMessage(venueQuery.error)}
          onRetry={() => venueQuery.refetch()}
        />
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 pb-12">
      {/* Header */}
      <header className="bg-linear-to-r from-turf-900 via-turf-800 to-turf-700 text-white shadow-sm">
        <div className="mx-auto flex max-w-5xl flex-col gap-4 px-4 py-6 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <div>
            <div className="inline-flex items-center gap-2 rounded-full bg-turf-950/40 px-3 py-1 text-xs font-medium text-turf-100">
              <span>Đặt sân trực tuyến</span>
              <span>•</span>
              <span>/{venue.slug}</span>
            </div>
            <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">{venue.name}</h1>
            <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1 text-sm text-turf-100">
              {venue.address && <span>Địa chỉ: {venue.address}</span>}
              {venue.phone && (
                <span>
                  Hotline:{' '}
                  <a href={`tel:${venue.phone}`} className="font-semibold text-white underline-offset-2 hover:underline">
                    {venue.phone}
                  </a>
                </span>
              )}
            </div>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <Link
              to="/owner"
              className="rounded-lg border border-white/25 bg-white/10 px-3.5 py-2 text-xs font-semibold text-white backdrop-blur-xs transition hover:bg-white/20"
            >
              Kênh chủ sân
            </Link>
          </div>
        </div>
      </header>

      <main className="mx-auto mt-6 max-w-5xl space-y-6 px-4 sm:px-6">
        {/* Confirmation mock screen */}
        {confirmation ? (
          <section className="rounded-2xl border border-turf-300 bg-white p-6 shadow-sm">
            <div className="flex items-start justify-between gap-4">
              <div>
                <span className="inline-flex rounded-full bg-turf-100 px-3 py-1 text-xs font-semibold text-turf-800">
                  Xác nhận giả lập (Chưa gọi API đặt sân)
                </span>
                <h2 className="mt-2 text-xl font-bold text-slate-900">Đặt sân mô phỏng thành công</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Đây là màn hình xem trước quy trình xác nhận. Dữ liệu chưa được ghi vào cơ sở dữ liệu.
                </p>
              </div>
              <span className="rounded-lg bg-slate-100 px-3 py-1.5 font-mono text-xs font-bold text-slate-700">
                {confirmation.mockCode}
              </span>
            </div>

            <dl className="mt-5 grid grid-cols-1 gap-3 rounded-xl bg-turf-50/70 p-4 text-sm sm:grid-cols-2">
              <div>
                <dt className="text-xs text-slate-500">Cụm sân</dt>
                <dd className="font-semibold text-slate-900">{confirmation.venueName}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Sân bóng</dt>
                <dd className="font-semibold text-slate-900">
                  {confirmation.pitchName} ({formatPitchType(confirmation.pitchType)})
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Ngày &amp; giờ đá</dt>
                <dd className="font-semibold text-slate-900">
                  {formatDisplayDate(confirmation.date)} • {confirmation.startTime} – {confirmation.endTime} (
                  {confirmation.durationMin} phút)
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Giá dự kiến</dt>
                <dd className="font-bold text-turf-800">{formatVnd(confirmation.price)}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Người đặt</dt>
                <dd className="font-medium text-slate-900">
                  {confirmation.customerName} — {confirmation.phone}
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Tên đội</dt>
                <dd className="font-medium text-slate-900">{confirmation.teamName || 'Không có'}</dd>
              </div>
            </dl>

            <div className="mt-5 flex flex-wrap gap-3">
              <button
                type="button"
                onClick={handleResetFlow}
                className="rounded-xl bg-turf-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-turf-800"
              >
                Chọn khung giờ khác
              </button>
            </div>
          </section>
        ) : (
          <>
            {/* Filter bar */}
            <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs sm:p-5">
              <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
                <h2 className="text-base font-bold text-slate-900">Tìm khung giờ trống</h2>
                <span className="inline-flex w-fit items-center rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-medium text-amber-800 ring-1 ring-amber-200">
                  Chế độ mô phỏng (Mock Availability)
                </span>
              </div>

              <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-3">
                <div>
                  <label htmlFor="booking-date" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
                    Ngày đá
                  </label>
                  <input
                    id="booking-date"
                    type="date"
                    value={date}
                    min={today}
                    max={maxDate}
                    onChange={(e) => {
                      setDate(e.target.value);
                      setSelected(null);
                    }}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
                  />
                </div>

                <div>
                  <label htmlFor="pitch-type" className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
                    Loại sân
                  </label>
                  <select
                    id="pitch-type"
                    value={pitchType}
                    onChange={(e) => {
                      setPitchType(e.target.value as PitchType | 'ALL');
                      setSelected(null);
                    }}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
                  >
                    <option value="ALL">Tất cả loại sân</option>
                    <option value="FIVE">Sân 5 người</option>
                    <option value="SEVEN">Sân 7 người</option>
                    <option value="ELEVEN">Sân 11 người</option>
                  </select>
                </div>

                <div>
                  <span className="block text-xs font-semibold uppercase tracking-wide text-slate-600">
                    Thời lượng
                  </span>
                  <div className="mt-1.5 grid grid-cols-3 gap-2">
                    {[60, 90, 120].map((mins) => (
                      <button
                        key={mins}
                        type="button"
                        onClick={() => {
                          setDurationMin(mins);
                          setSelected(null);
                        }}
                        className={`rounded-xl border px-3 py-2 text-sm font-semibold transition ${
                          durationMin === mins
                            ? 'border-turf-700 bg-turf-700 text-white'
                            : 'border-slate-300 bg-white text-slate-700 hover:border-turf-500 hover:text-turf-800'
                        }`}
                      >
                        {mins}p
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            </section>

            {/* Booking form when a slot is clicked */}
            {selected && (
              <section className="rounded-2xl border-2 border-turf-600 bg-white p-5 shadow-md">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h3 className="text-lg font-bold text-slate-900">
                      Thông tin đặt sân — {selected.pitch.pitchName}
                    </h3>
                    <p className="mt-0.5 text-sm text-turf-800">
                      {formatDisplayDate(date)} • {selected.slot.startTime} – {selected.slot.endTime} (
                      {selected.slot.durationMin} phút) •{' '}
                      <span className="font-bold">{formatVnd(selected.slot.price)}</span>
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setSelected(null)}
                    className="rounded-lg px-2.5 py-1 text-xs font-medium text-slate-500 hover:bg-slate-100 hover:text-slate-700"
                  >
                    Đóng
                  </button>
                </div>

                <form onSubmit={handleConfirmMock} className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-3">
                  <div>
                    <label htmlFor="customer-name" className="block text-xs font-semibold text-slate-700">
                      Họ tên *
                    </label>
                    <input
                      id="customer-name"
                      type="text"
                      required
                      value={customerName}
                      onChange={(e) => setCustomerName(e.target.value)}
                      placeholder="Nguyễn Văn A"
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
                    />
                  </div>
                  <div>
                    <label htmlFor="customer-phone" className="block text-xs font-semibold text-slate-700">
                      Số điện thoại *
                    </label>
                    <input
                      id="customer-phone"
                      type="tel"
                      required
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      placeholder="0912345678"
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
                    />
                  </div>
                  <div>
                    <label htmlFor="team-name" className="block text-xs font-semibold text-slate-700">
                      Tên đội (tuỳ chọn)
                    </label>
                    <input
                      id="team-name"
                      type="text"
                      value={teamName}
                      onChange={(e) => setTeamName(e.target.value)}
                      placeholder="FC Thanh Xuân"
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-turf-600 focus:ring-2 focus:ring-turf-200 focus:outline-none"
                    />
                  </div>

                  {formError && (
                    <div className="sm:col-span-3">
                      <p className="text-sm font-medium text-rose-700">{formError}</p>
                    </div>
                  )}

                  <div className="flex items-center justify-end gap-3 sm:col-span-3">
                    <button
                      type="button"
                      onClick={() => setSelected(null)}
                      className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Huỷ
                    </button>
                    <button
                      type="submit"
                      className="rounded-xl bg-turf-700 px-5 py-2 text-sm font-semibold text-white transition hover:bg-turf-800"
                    >
                      Xác nhận đặt sân (giả lập)
                    </button>
                  </div>
                </form>
              </section>
            )}

            {/* Available slots list */}
            <section className="space-y-4">
              {availabilityQuery.isLoading ? (
                <LoadingSpinner label="Đang tải khung giờ trống..." />
              ) : availabilityQuery.isError ? (
                <ErrorBanner
                  message={extractApiErrorMessage(availabilityQuery.error)}
                  onRetry={() => availabilityQuery.refetch()}
                />
              ) : !availabilityQuery.data || availabilityQuery.data.pitches.length === 0 ? (
                <EmptyState
                  title="Không có sân phù hợp"
                  description="Thử chọn loại sân khác hoặc liên hệ trực tiếp với chủ sân để được hỗ trợ."
                />
              ) : (
                availabilityQuery.data.pitches.map((pitch) => (
                  <div
                    key={pitch.pitchId}
                    className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs sm:p-5"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                      <div className="flex items-center gap-2.5">
                        <h3 className="text-base font-bold text-slate-900">{pitch.pitchName}</h3>
                        <span className="rounded-full bg-turf-100 px-2.5 py-0.5 text-xs font-semibold text-turf-800">
                          {formatPitchType(pitch.pitchType)}
                        </span>
                      </div>
                      <span className="text-xs text-slate-500">{pitch.slots.length} khung giờ trống</span>
                    </div>

                    {pitch.slots.length === 0 ? (
                      <p className="py-4 text-sm text-slate-500">Không còn khung giờ trống trong ngày đã chọn.</p>
                    ) : (
                      <div className="mt-3 grid grid-cols-2 gap-2.5 sm:grid-cols-4 md:grid-cols-5">
                        {pitch.slots.map((slot) => {
                          const isSelected = selected?.slot.id === slot.id;
                          return (
                            <button
                              key={slot.id}
                              type="button"
                              onClick={() => handleSelectSlot(pitch, slot)}
                              className={`flex flex-col items-start rounded-xl border p-2.5 text-left transition ${
                                isSelected
                                  ? 'border-turf-700 bg-turf-700 text-white shadow-xs'
                                  : 'border-slate-200 bg-turf-50/40 text-slate-900 hover:border-turf-500 hover:bg-turf-50'
                              }`}
                            >
                              <span className="font-mono text-sm font-bold">
                                {slot.startTime} – {slot.endTime}
                              </span>
                              <span
                                className={`mt-1 text-xs font-semibold ${
                                  isSelected ? 'text-turf-100' : 'text-turf-800'
                                }`}
                              >
                                {formatVnd(slot.price)}
                              </span>
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </div>
                ))
              )}
            </section>
          </>
        )}

        {/* Real venue details & pricing rules from API */}
        <section className="space-y-4 pt-2">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Bảng giá niêm yết</h2>
            <p className="text-sm text-slate-600">Dữ liệu bảng giá được tải trực tiếp từ hệ thống của cụm sân.</p>
          </div>
          <PriceRulesTable rules={venue.priceRules ?? []} />
        </section>

        <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
            <h3 className="text-base font-bold text-slate-900">Giờ mở cửa trong tuần</h3>
            {(venue.openingHours ?? []).length === 0 ? (
              <p className="mt-2 text-sm text-slate-500">Chưa cấu hình giờ mở cửa.</p>
            ) : (
              <ul className="mt-3 divide-y divide-slate-100 text-sm">
                {(venue.openingHours ?? []).map((oh) => (
                  <li key={oh.weekday} className="flex items-center justify-between py-2">
                    <span className="font-medium text-slate-700">{formatWeekdayFull(oh.weekday)}</span>
                    <span className="font-mono text-xs font-semibold text-turf-800">
                      {formatTimeHm(oh.openTime)} – {formatTimeHm(oh.closeTime, true)}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
            <h3 className="text-base font-bold text-slate-900">Quy định đặt &amp; huỷ sân</h3>
            <dl className="mt-3 space-y-2.5 text-sm">
              <div className="flex justify-between gap-2">
                <dt className="text-slate-600">Bước nhảy khung giờ</dt>
                <dd className="font-semibold text-slate-900">{venue.slotStepMin} phút</dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt className="text-slate-600">Đặt trước tối thiểu</dt>
                <dd className="font-semibold text-slate-900">{venue.minNoticeMin} phút</dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt className="text-slate-600">Đặt trước tối đa</dt>
                <dd className="font-semibold text-slate-900">{venue.maxAdvanceDays} ngày</dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt className="text-slate-600">Thời hạn huỷ miễn phí</dt>
                <dd className="font-semibold text-slate-900">Trước {venue.cancelBeforeHours} giờ</dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt className="text-slate-600">Giới hạn lượt chờ / SĐT</dt>
                <dd className="font-semibold text-slate-900">{venue.maxPendingPerPhone} lượt</dd>
              </div>
            </dl>
          </div>
        </section>
      </main>
    </div>
  );
}
