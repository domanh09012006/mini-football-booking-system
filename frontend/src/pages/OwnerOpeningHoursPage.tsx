import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { Button } from '../components/ui/Button';
import { ConfirmModal } from '../components/ui/ConfirmModal';
import { useToast } from '../components/ui/Toast';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import {
  useCreateClosures,
  useDeleteClosure,
  useOwnerClosures,
  useOwnerOpeningHours,
  useOwnerPitches,
  useUpdateOpeningHours,
} from '../hooks/useOwnerData';
import { useUnsavedChanges } from '../hooks/useUnsavedChanges';
import type {
  ClosureResponse,
  CreateClosuresResponse,
  OwnerOpeningHourItem,
} from '../types/api';
import { formatWeekdayFull } from '../utils/format';
import {
  formatVnDateTimeRange,
  generateTimeOptions,
  getVnDefaultDateTimeLocal,
  timeHmToMinutes,
  vnDateTimeLocalToIso,
} from '../utils/vietnamTime';

const DEFAULT_OPEN = '06:00';
const DEFAULT_CLOSE = '24:00';

function normalizeDaysEqual(a: OwnerOpeningHourItem[], b: OwnerOpeningHourItem[]): boolean {
  if (a.length !== b.length) return false;
  return a.every((dayA, i) => {
    const dayB = b[i];
    if (!dayB) return false;
    if (dayA.weekday !== dayB.weekday || dayA.closed !== dayB.closed) return false;
    if (dayA.closed) return true;
    return dayA.openTime === dayB.openTime && dayA.closeTime === dayB.closeTime;
  });
}

export function OwnerOpeningHoursPage() {
  const { currentVenue } = useCurrentVenue();
  const { showToast } = useToast();
  const { setHasUnsavedChanges } = useUnsavedChanges();

  const slotStepMin = currentVenue?.slotStepMin ?? 30;
  const openOptions = useMemo(() => generateTimeOptions(slotStepMin, false), [slotStepMin]);
  const closeOptions = useMemo(() => generateTimeOptions(slotStepMin, true), [slotStepMin]);

  // Queries & Mutations
  const hoursQuery = useOwnerOpeningHours(currentVenue?.id);
  const saveHoursMutation = useUpdateOpeningHours(currentVenue?.id, currentVenue?.slug);

  const pitchesQuery = useOwnerPitches(currentVenue?.id);
  const [includePast, setIncludePast] = useState(false);
  const closuresQuery = useOwnerClosures(currentVenue?.id, includePast);
  const createClosuresMutation = useCreateClosures(currentVenue?.id);
  const deleteClosureMutation = useDeleteClosure(currentVenue?.id);

  // Opening hours local draft
  const [draftDays, setDraftDays] = useState<OwnerOpeningHourItem[]>([]);
  const [hoursErrors, setHoursErrors] = useState<Record<string, string>>({});
  const [hoursBannerError, setHoursBannerError] = useState<string | null>(null);
  const initializedVenueRef = useRef<number | null>(null);

  // Closure form state
  const [selectedPitchIds, setSelectedPitchIds] = useState<number[]>([]);
  const [startLocal, setStartLocal] = useState<string>(() => getVnDefaultDateTimeLocal(2));
  const [endLocal, setEndLocal] = useState<string>(() => getVnDefaultDateTimeLocal(4));
  const [reason, setReason] = useState('');
  const [closureErrors, setClosureErrors] = useState<Record<string, string>>({});
  const [closureBannerError, setClosureBannerError] = useState<string | null>(null);
  const [lastConflictWarning, setLastConflictWarning] = useState<CreateClosuresResponse | null>(null);
  const [pendingDeleteClosure, setPendingDeleteClosure] = useState<ClosureResponse | null>(null);

  // Reset local draft when switching venue
  useEffect(() => {
    initializedVenueRef.current = null;
    setDraftDays([]);
    setHoursErrors({});
    setHoursBannerError(null);
    setSelectedPitchIds([]);
    setClosureErrors({});
    setClosureBannerError(null);
    setLastConflictWarning(null);
  }, [currentVenue?.id]);

  // Initialize draft from server once per venue load (so background refetch never wipes unsaved edits)
  useEffect(() => {
    if (!currentVenue?.id || !hoursQuery.data) return;
    if (initializedVenueRef.current === currentVenue.id) return;
    setDraftDays(
      hoursQuery.data.map((d) => ({
        weekday: d.weekday,
        closed: d.closed,
        openTime: d.openTime,
        closeTime: d.closeTime,
      })),
    );
    initializedVenueRef.current = currentVenue.id;
  }, [hoursQuery.data, currentVenue?.id]);

  const isDirty = useMemo(() => {
    if (!hoursQuery.data || draftDays.length === 0) return false;
    return !normalizeDaysEqual(draftDays, hoursQuery.data);
  }, [draftDays, hoursQuery.data]);

  // Sync unsaved changes context + browser beforeunload warning
  useEffect(() => {
    setHasUnsavedChanges(isDirty);
    if (!isDirty) return;
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => {
      window.removeEventListener('beforeunload', handleBeforeUnload);
    };
  }, [isDirty, setHasUnsavedChanges]);

  useEffect(() => {
    return () => setHasUnsavedChanges(false);
  }, [setHasUnsavedChanges]);

  if (!currentVenue) {
    return null;
  }

  const pitches = pitchesQuery.data ?? [];
  const closures = closuresQuery.data ?? [];

  const updateDay = (weekday: number, patch: Partial<OwnerOpeningHourItem>) => {
    setDraftDays((prev) =>
      prev.map((day) => {
        if (day.weekday !== weekday) return day;
        const next = { ...day, ...patch };
        if (!next.closed) {
          next.openTime = next.openTime || DEFAULT_OPEN;
          next.closeTime = next.closeTime || DEFAULT_CLOSE;
        } else {
          next.openTime = null;
          next.closeTime = null;
        }
        return next;
      }),
    );
    setHoursErrors((prev) => {
      const next = { ...prev };
      delete next[`weekday.${weekday}`];
      delete next[`weekday.${weekday}.openTime`];
      delete next[`weekday.${weekday}.closeTime`];
      return next;
    });
    setHoursBannerError(null);
  };

  const applyHoursToAllDays = (source: OwnerOpeningHourItem) => {
    const open = source.openTime || DEFAULT_OPEN;
    const close = source.closeTime || DEFAULT_CLOSE;
    setDraftDays((prev) =>
      prev.map((day) => ({
        weekday: day.weekday,
        closed: false,
        openTime: open,
        closeTime: close,
      })),
    );
    setHoursErrors({});
    setHoursBannerError(null);
    showToast(`Đã áp dụng khung giờ ${open} – ${close} cho cả 7 ngày (chưa lưu)`, 'info');
  };

  const handleSaveOpeningHours = async () => {
    setHoursErrors({});
    setHoursBannerError(null);

    // Client-side validation
    const localErrors: Record<string, string> = {};
    for (const day of draftDays) {
      if (!day.closed) {
        if (!day.openTime) {
          localErrors[`weekday.${day.weekday}.openTime`] = 'Vui lòng chọn giờ mở cửa';
        }
        if (!day.closeTime) {
          localErrors[`weekday.${day.weekday}.closeTime`] = 'Vui lòng chọn giờ đóng cửa';
        }
        if (day.openTime && day.closeTime && timeHmToMinutes(day.openTime) >= timeHmToMinutes(day.closeTime)) {
          localErrors[`weekday.${day.weekday}.closeTime`] = `${formatWeekdayFull(day.weekday)}: giờ đóng cửa phải sau giờ mở cửa`;
        }
      }
    }

    if (Object.keys(localErrors).length > 0) {
      setHoursErrors(localErrors);
      return;
    }

    try {
      const saved = await saveHoursMutation.mutateAsync(draftDays);
      setDraftDays(
        saved.map((d) => ({
          weekday: d.weekday,
          closed: d.closed,
          openTime: d.openTime,
          closeTime: d.closeTime,
        })),
      );
      setHasUnsavedChanges(false);
      showToast('Đã lưu giờ mở cửa cụm sân', 'success');
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        setHoursErrors(parsed.fieldErrors);
        setHoursBannerError('Một số khung giờ chưa hợp lệ, vui lòng kiểm tra lại bên dưới.');
      } else {
        setHoursBannerError(parsed.message);
      }
    }
  };

  const togglePitchSelection = (pitchId: number) => {
    setSelectedPitchIds((prev) =>
      prev.includes(pitchId) ? prev.filter((id) => id !== pitchId) : [...prev, pitchId],
    );
    setClosureErrors((prev) => ({ ...prev, pitchIds: '' }));
  };

  const allPitchesSelected = pitches.length > 0 && selectedPitchIds.length === pitches.length;
  const handleToggleAllPitches = () => {
    if (allPitchesSelected) {
      setSelectedPitchIds([]);
    } else {
      setSelectedPitchIds(pitches.map((p) => p.id));
    }
    setClosureErrors((prev) => ({ ...prev, pitchIds: '' }));
  };

  const handleCreateClosure = async (event: React.FormEvent) => {
    event.preventDefault();
    setClosureErrors({});
    setClosureBannerError(null);
    setLastConflictWarning(null);

    const localErrors: Record<string, string> = {};
    if (selectedPitchIds.length === 0) {
      localErrors.pitchIds = 'Vui lòng chọn ít nhất một sân';
    }
    if (!startLocal) {
      localErrors.startAt = 'Vui lòng chọn thời điểm bắt đầu';
    }
    if (!endLocal) {
      localErrors.endAt = 'Vui lòng chọn thời điểm kết thúc';
    }

    const startIso = vnDateTimeLocalToIso(startLocal);
    const endIso = vnDateTimeLocalToIso(endLocal);
    if (startIso && endIso) {
      const startMs = Date.parse(startIso);
      const endMs = Date.parse(endIso);
      if (!Number.isNaN(startMs) && !Number.isNaN(endMs)) {
        if (endMs <= startMs) {
          localErrors.endAt = 'Thời điểm kết thúc phải sau thời điểm bắt đầu';
        } else if (endMs <= Date.now()) {
          localErrors.endAt = 'Thời điểm kết thúc phải ở tương lai';
        } else if (endMs - startMs > 365 * 24 * 60 * 60 * 1000) {
          localErrors.endAt = 'Khoảng đóng sân không được vượt quá 365 ngày';
        }
      }
    }

    if (reason.trim().length > 200) {
      localErrors.reason = 'Lý do tối đa 200 ký tự';
    }

    if (Object.keys(localErrors).length > 0) {
      setClosureErrors(localErrors);
      return;
    }

    try {
      const response = await createClosuresMutation.mutateAsync({
        pitchIds: selectedPitchIds,
        startAt: startIso,
        endAt: endIso,
        reason: reason.trim() || null,
      });
      showToast(`Đã thêm ${response.closures.length} khoảng đóng sân`, 'success');
      if (response.totalConflictingBookings > 0) {
        setLastConflictWarning(response);
      }
      setReason('');
      setSelectedPitchIds([]);
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        setClosureErrors(parsed.fieldErrors);
      } else {
        setClosureBannerError(parsed.message);
      }
    }
  };

  const handleConfirmDeleteClosure = async () => {
    if (!pendingDeleteClosure) return;
    const target = pendingDeleteClosure;
    try {
      await deleteClosureMutation.mutateAsync(target.id);
      setPendingDeleteClosure(null);
      showToast(`Đã xóa khoảng đóng sân của ${target.pitchName}`, 'success');
    } catch (error) {
      showToast(parseApiError(error).message, 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-slate-900">Giờ mở cửa &amp; bảo trì</h2>
        <p className="mt-1 text-sm text-slate-600">
          Cấu hình khung giờ hoạt động theo bước {slotStepMin} phút của cụm sân và các khoảng tạm đóng sân bảo trì.
        </p>
      </div>

      {/* Section 1: 7-Day Opening Hours (Stitch B8) */}
      <section
        aria-labelledby="opening-hours-heading"
        className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:p-6"
      >
        <div className="flex flex-col justify-between gap-4 border-b border-slate-200 pb-5 sm:flex-row sm:items-center">
          <div>
            <div className="flex flex-wrap items-center gap-2.5">
              <h3 id="opening-hours-heading" className="text-lg font-bold text-slate-900">
                Giờ mở cửa theo ngày trong tuần
              </h3>
              {isDirty && (
                <span
                  role="status"
                  className="inline-flex items-center gap-1.5 rounded-full border border-peak-500/40 bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800"
                >
                  <span className="h-1.5 w-1.5 rounded-full bg-peak-600" />
                  Chưa lưu thay đổi
                </span>
              )}
            </div>
            <p className="mt-0.5 text-sm text-slate-600">
              Khung giờ mặc định từ Thứ Hai đến Chủ nhật (giờ đóng hỗ trợ đến 24:00).
            </p>
          </div>

          <Button
            type="button"
            loading={saveHoursMutation.isPending}
            disabled={hoursQuery.isLoading || draftDays.length === 0}
            onClick={() => void handleSaveOpeningHours()}
          >
            {saveHoursMutation.isPending ? 'Đang lưu...' : 'Lưu giờ mở cửa'}
          </Button>
        </div>

        {hoursBannerError && (
          <div
            role="alert"
            className="mt-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700"
          >
            {hoursBannerError}
          </div>
        )}

        {hoursQuery.isLoading ? (
          <LoadingSpinner label="Đang tải giờ mở cửa..." />
        ) : hoursQuery.isError ? (
          <div className="mt-4">
            <ErrorBanner
              title="Không thể tải giờ mở cửa"
              message={parseApiError(hoursQuery.error).message}
              onRetry={() => void hoursQuery.refetch()}
            />
          </div>
        ) : (
          <div className="mt-4 divide-y divide-slate-100">
            {draftDays.map((day) => {
              const dayErr =
                hoursErrors[`weekday.${day.weekday}`] ||
                hoursErrors[`weekday.${day.weekday}.openTime`] ||
                hoursErrors[`weekday.${day.weekday}.closeTime`];
              const openErr = Boolean(hoursErrors[`weekday.${day.weekday}.openTime`]);
              const closeErr = Boolean(hoursErrors[`weekday.${day.weekday}.closeTime`]);

              return (
                <div key={day.weekday} className="py-3.5">
                  <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
                    {/* Weekday label + closed badge */}
                    <div className="flex items-center justify-between gap-2 md:w-44 md:shrink-0">
                      <div className="flex items-center gap-2">
                        <span className="text-sm font-semibold text-slate-900">
                          {formatWeekdayFull(day.weekday)}
                        </span>
                        {day.closed && (
                          <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600">
                            Nghỉ cả ngày
                          </span>
                        )}
                      </div>

                      {/* Mobile closed switch */}
                      <div className="flex items-center gap-2 md:hidden">
                        <span className="text-xs text-slate-500">Nghỉ cả ngày</span>
                        <button
                          type="button"
                          role="switch"
                          aria-checked={day.closed}
                          aria-label={`Nghỉ cả ngày ${formatWeekdayFull(day.weekday)}`}
                          onClick={() => updateDay(day.weekday, { closed: !day.closed })}
                          className={`relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                            day.closed ? 'bg-turf-700' : 'bg-slate-300'
                          }`}
                        >
                          <span
                            className={`pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow transition ${
                              day.closed ? 'translate-x-5' : 'translate-x-0'
                            }`}
                          />
                        </button>
                      </div>
                    </div>

                    {/* Open & Close Time Selects */}
                    <div className="grid flex-1 grid-cols-2 gap-3 sm:max-w-md">
                      <div>
                        <label
                          htmlFor={`open-day-${day.weekday}`}
                          className="mb-1 block text-xs font-medium text-slate-500 md:sr-only"
                        >
                          Giờ mở ({formatWeekdayFull(day.weekday)})
                        </label>
                        <select
                          id={`open-day-${day.weekday}`}
                          disabled={day.closed}
                          value={day.openTime ?? DEFAULT_OPEN}
                          onChange={(e) => updateDay(day.weekday, { openTime: e.target.value })}
                          className={`min-h-[44px] w-full rounded-lg border px-3 text-sm font-medium tabular-nums focus:ring-2 focus:outline-none disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400 ${
                            openErr
                              ? 'border-red-500 bg-white text-slate-900 focus:border-red-600 focus:ring-red-200'
                              : 'border-slate-300 bg-white text-slate-900 focus:border-turf-700 focus:ring-turf-100'
                          }`}
                        >
                          {day.openTime && !openOptions.includes(day.openTime) && (
                            <option value={day.openTime}>{day.openTime}</option>
                          )}
                          {openOptions.map((t) => (
                            <option key={t} value={t}>
                              {t}
                            </option>
                          ))}
                        </select>
                      </div>

                      <div>
                        <label
                          htmlFor={`close-day-${day.weekday}`}
                          className="mb-1 block text-xs font-medium text-slate-500 md:sr-only"
                        >
                          Giờ đóng ({formatWeekdayFull(day.weekday)})
                        </label>
                        <select
                          id={`close-day-${day.weekday}`}
                          disabled={day.closed}
                          value={day.closeTime ?? DEFAULT_CLOSE}
                          onChange={(e) => updateDay(day.weekday, { closeTime: e.target.value })}
                          className={`min-h-[44px] w-full rounded-lg border px-3 text-sm font-medium tabular-nums focus:ring-2 focus:outline-none disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400 ${
                            closeErr
                              ? 'border-red-500 bg-white text-slate-900 focus:border-red-600 focus:ring-red-200'
                              : 'border-slate-300 bg-white text-slate-900 focus:border-turf-700 focus:ring-turf-100'
                          }`}
                        >
                          {day.closeTime && !closeOptions.includes(day.closeTime) && (
                            <option value={day.closeTime}>{day.closeTime}</option>
                          )}
                          {closeOptions.map((t) => (
                            <option key={t} value={t}>
                              {t}
                            </option>
                          ))}
                        </select>
                      </div>
                    </div>

                    {/* Apply-all button + Desktop closed switch */}
                    <div className="flex items-center justify-between gap-3 md:justify-end">
                      {!day.closed ? (
                        <button
                          type="button"
                          onClick={() => applyHoursToAllDays(day)}
                          className="min-h-[36px] rounded-lg px-2.5 text-xs font-semibold text-turf-700 transition hover:bg-turf-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                        >
                          Áp dụng giờ này cho tất cả các ngày
                        </button>
                      ) : (
                        <span className="text-xs text-slate-400">—</span>
                      )}

                      <div className="hidden items-center gap-2 md:flex">
                        <span className="text-xs text-slate-500">Nghỉ cả ngày</span>
                        <button
                          type="button"
                          role="switch"
                          aria-checked={day.closed}
                          aria-label={`Nghỉ cả ngày ${formatWeekdayFull(day.weekday)}`}
                          onClick={() => updateDay(day.weekday, { closed: !day.closed })}
                          className={`relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                            day.closed ? 'bg-turf-700' : 'bg-slate-300'
                          }`}
                        >
                          <span
                            className={`pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow transition ${
                              day.closed ? 'translate-x-5' : 'translate-x-0'
                            }`}
                          />
                        </button>
                      </div>
                    </div>
                  </div>

                  {dayErr && (
                    <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {dayErr}
                    </p>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Section 2: Closures / Maintenance (Stitch B8 2-column layout) */}
      <section className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
        {/* Left (7/12): Active / Past Closures List */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:p-6 lg:col-span-7">
          <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="text-lg font-bold text-slate-900">Khoảng đóng sân / Bảo trì</h3>
              <p className="mt-0.5 text-sm text-slate-600">
                Các khung giờ tạm ngừng nhận đặt sân (hiển thị cố định theo giờ Việt Nam UTC+7).
              </p>
            </div>
            <label className="inline-flex min-h-[36px] cursor-pointer items-center gap-2 text-xs font-medium text-slate-700">
              <input
                type="checkbox"
                checked={includePast}
                onChange={(e) => setIncludePast(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300 text-turf-700 focus:ring-turf-600"
              />
              <span>Hiển thị lịch đã qua</span>
            </label>
          </div>

          {lastConflictWarning && lastConflictWarning.totalConflictingBookings > 0 && (
            <div
              role="status"
              aria-live="polite"
              className="mb-4 rounded-xl border border-peak-500/40 bg-peak-100 px-4 py-3 text-sm text-peak-800"
            >
              <p className="font-bold">
                Cảnh báo: Có {lastConflictWarning.totalConflictingBookings} lượt đặt đã xác nhận bị trùng khoảng đóng sân vừa tạo
              </p>
              <p className="mt-1 text-xs">
                Các lượt đặt cũ <strong>không tự động bị hủy</strong>. Vui lòng liên hệ khách để sắp xếp lại:
              </p>
              <ul className="mt-1.5 list-disc space-y-0.5 pl-5 text-xs font-medium">
                {lastConflictWarning.conflictingBookings
                  .filter((c) => c.count > 0)
                  .map((c) => (
                    <li key={c.pitchId}>
                      {c.pitchName}: {c.count} lượt đặt bị ảnh hưởng
                    </li>
                  ))}
              </ul>
            </div>
          )}

          {closuresQuery.isLoading ? (
            <LoadingSpinner label="Đang tải danh sách bảo trì..." />
          ) : closuresQuery.isError ? (
            <ErrorBanner
              title="Không thể tải danh sách khoảng đóng sân"
              message={parseApiError(closuresQuery.error).message}
              onRetry={() => void closuresQuery.refetch()}
            />
          ) : closures.length === 0 ? (
            <EmptyState
              title="Chưa có khoảng đóng sân nào"
              description="Khi cần bảo dưỡng cỏ, thay đèn hoặc tổ chức giải, hãy thêm khoảng đóng sân ở biểu mẫu bên cạnh."
            />
          ) : (
            <div className="space-y-3">
              {closures.map((closure) => (
                <div
                  key={closure.id}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-4 sm:flex-row sm:items-center"
                >
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="inline-flex rounded-full bg-turf-100 px-2.5 py-0.5 text-xs font-bold text-turf-800">
                        {closure.pitchName}
                      </span>
                      <span className="text-sm font-semibold text-slate-900 tabular-nums">
                        {formatVnDateTimeRange(closure.startAt, closure.endAt)}
                      </span>
                    </div>
                    <p className="text-sm text-slate-600">
                      Lý do:{' '}
                      <span className="font-medium text-slate-900">
                        {closure.reason || 'Bảo trì / đóng sân tạm thời'}
                      </span>
                    </p>
                  </div>

                  <button
                    type="button"
                    onClick={() => setPendingDeleteClosure(closure)}
                    className="inline-flex min-h-[40px] shrink-0 items-center justify-center self-start rounded-lg border border-red-200 bg-white px-3.5 text-xs font-semibold text-red-600 transition hover:bg-red-50 focus-visible:ring-2 focus-visible:ring-red-600 focus-visible:outline-none sm:self-center"
                  >
                    Xóa
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Right (5/12): Add Closure Form */}
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:p-6 lg:col-span-5">
          <h3 className="text-lg font-bold text-slate-900">Thêm khoảng đóng sân</h3>
          <p className="mt-0.5 mb-5 text-sm text-slate-600">
            Khóa lịch đặt trực tuyến trong thời gian bảo trì (giờ nhập được hiểu là giờ Việt Nam UTC+7).
          </p>

          {closureBannerError && (
            <div
              role="alert"
              className="mb-4 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm font-medium text-red-700"
            >
              {closureBannerError}
            </div>
          )}

          {pitches.length === 0 ? (
            <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-600">
              Cụm sân chưa có sân nào để tạo lịch đóng sân.{' '}
              <Link to="/owner/pitches" className="font-semibold text-turf-700 hover:underline">
                Thêm sân ngay →
              </Link>
            </div>
          ) : (
            <form onSubmit={handleCreateClosure} noValidate className="space-y-4">
              {/* Multi-pitch selector */}
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-medium text-slate-700">
                    Chọn sân <span className="text-red-600">*</span>
                  </span>
                  <button
                    type="button"
                    onClick={handleToggleAllPitches}
                    className="text-xs font-semibold text-turf-700 hover:underline"
                  >
                    {allPitchesSelected ? 'Bỏ chọn tất cả' : 'Tất cả sân'}
                  </button>
                </div>
                <div className="mt-2 flex flex-wrap gap-2">
                  {pitches.map((pitch) => {
                    const checked = selectedPitchIds.includes(pitch.id);
                    return (
                      <button
                        key={pitch.id}
                        type="button"
                        aria-pressed={checked}
                        onClick={() => togglePitchSelection(pitch.id)}
                        className={`inline-flex min-h-[40px] items-center gap-1.5 rounded-full border px-3.5 text-xs font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                          checked
                            ? 'border-turf-700 bg-turf-700 text-white'
                            : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                        }`}
                      >
                        <span>{pitch.name}</span>
                        {!pitch.active && <span className="opacity-75">(tắt)</span>}
                      </button>
                    );
                  })}
                </div>
                {closureErrors.pitchIds && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {closureErrors.pitchIds}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="closure-start" className="block text-sm font-medium text-slate-700">
                  Từ (ngày &amp; giờ VN) <span className="text-red-600">*</span>
                </label>
                <input
                  id="closure-start"
                  type="datetime-local"
                  value={startLocal}
                  onChange={(e) => {
                    setStartLocal(e.target.value);
                    setClosureErrors((prev) => ({ ...prev, startAt: '', endAt: '' }));
                  }}
                  aria-invalid={closureErrors.startAt ? 'true' : 'false'}
                  className={`mt-1.5 min-h-[44px] w-full rounded-lg border px-3 text-sm text-slate-900 tabular-nums focus:ring-2 focus:outline-none ${
                    closureErrors.startAt
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                      : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                  }`}
                />
                {closureErrors.startAt && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {closureErrors.startAt}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="closure-end" className="block text-sm font-medium text-slate-700">
                  Đến (ngày &amp; giờ VN) <span className="text-red-600">*</span>
                </label>
                <input
                  id="closure-end"
                  type="datetime-local"
                  value={endLocal}
                  onChange={(e) => {
                    setEndLocal(e.target.value);
                    setClosureErrors((prev) => ({ ...prev, endAt: '' }));
                  }}
                  aria-invalid={closureErrors.endAt ? 'true' : 'false'}
                  className={`mt-1.5 min-h-[44px] w-full rounded-lg border px-3 text-sm text-slate-900 tabular-nums focus:ring-2 focus:outline-none ${
                    closureErrors.endAt
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                      : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                  }`}
                />
                {closureErrors.endAt && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {closureErrors.endAt}
                  </p>
                )}
              </div>

              <div>
                <label htmlFor="closure-reason" className="block text-sm font-medium text-slate-700">
                  Lý do đóng sân
                </label>
                <input
                  id="closure-reason"
                  type="text"
                  maxLength={200}
                  placeholder="Ví dụ: Bảo dưỡng mặt cỏ, thay đèn LED..."
                  value={reason}
                  onChange={(e) => {
                    setReason(e.target.value);
                    setClosureErrors((prev) => ({ ...prev, reason: '' }));
                  }}
                  className={`mt-1.5 min-h-[44px] w-full rounded-lg border px-3.5 text-sm text-slate-900 placeholder:text-slate-400 focus:ring-2 focus:outline-none ${
                    closureErrors.reason
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                      : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                  }`}
                />
                {closureErrors.reason && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {closureErrors.reason}
                  </p>
                )}
              </div>

              <Button type="submit" fullWidth loading={createClosuresMutation.isPending}>
                {createClosuresMutation.isPending ? 'Đang thêm...' : '+ Thêm khoảng đóng sân'}
              </Button>
            </form>
          )}
        </div>
      </section>

      {/* Confirm Delete Closure Modal */}
      <ConfirmModal
        open={Boolean(pendingDeleteClosure)}
        title="Xóa khoảng đóng sân?"
        description={
          pendingDeleteClosure ? (
            <p>
              Bạn có chắc muốn xóa lịch đóng sân của{' '}
              <strong className="text-slate-900">{pendingDeleteClosure.pitchName}</strong> (
              {formatVnDateTimeRange(pendingDeleteClosure.startAt, pendingDeleteClosure.endAt)})?
            </p>
          ) : null
        }
        confirmLabel="Xóa lịch đóng sân"
        danger
        loading={deleteClosureMutation.isPending}
        onConfirm={() => void handleConfirmDeleteClosure()}
        onClose={() => setPendingDeleteClosure(null)}
      />
    </div>
  );
}
