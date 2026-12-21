import { useEffect, useMemo, useState } from 'react';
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
  useCreatePriceRule,
  useDeletePriceRule,
  useOwnerPriceCoverage,
  useOwnerPriceQuote,
  useOwnerPriceRules,
  useUpdatePriceRule,
} from '../hooks/useOwnerData';
import type {
  PitchType,
  PriceRuleConflictDetail,
  PriceRuleResponse,
} from '../types/api';
import {
  formatPitchType,
  formatVnd,
  formatWeekdayFull,
  formatWeekdays,
  formatWeekdayShort,
} from '../utils/format';
import {
  generateTimeOptions,
  getVnTodayDateString,
  isPeakPriceLabel,
  timeHmToMinutes,
} from '../utils/vietnamTime';

const PITCH_TYPES: { value: PitchType; label: string }[] = [
  { value: 'FIVE', label: 'Sân 5' },
  { value: 'SEVEN', label: 'Sân 7' },
  { value: 'ELEVEN', label: 'Sân 11' },
];

const ALL_WEEKDAYS = [1, 2, 3, 4, 5, 6, 7] as const;
const QUOTE_DURATIONS = [60, 90, 120] as const;
const LABEL_SUGGESTIONS = ['Giờ thường', 'Giờ cao điểm', 'Cuối tuần'] as const;

export function OwnerPricingPage() {
  const { currentVenue } = useCurrentVenue();
  const { showToast } = useToast();

  const slotStepMin = currentVenue?.slotStepMin ?? 30;
  const startTimeOptions = useMemo(() => generateTimeOptions(slotStepMin, false), [slotStepMin]);
  const endTimeOptions = useMemo(() => generateTimeOptions(slotStepMin, true), [slotStepMin]);
  const quoteStartOptions = startTimeOptions;

  // Queries & Mutations
  const rulesQuery = useOwnerPriceRules(currentVenue?.id);
  const coverageQuery = useOwnerPriceCoverage(currentVenue?.id);
  const createRuleMutation = useCreatePriceRule(currentVenue?.id, currentVenue?.slug);
  const updateRuleMutation = useUpdatePriceRule(currentVenue?.id, currentVenue?.slug);
  const deleteRuleMutation = useDeletePriceRule(currentVenue?.id, currentVenue?.slug);

  // Active tab in rule list
  const [activePitchType, setActivePitchType] = useState<PitchType>('FIVE');

  // Price Quote Preview state
  const [quotePitchType, setQuotePitchType] = useState<PitchType>('FIVE');
  const [quoteDate, setQuoteDate] = useState<string>(() => getVnTodayDateString(0));
  const [quoteStartTime, setQuoteStartTime] = useState<string>(() =>
    slotStepMin === 60 ? '16:00' : '16:30',
  );
  const [quoteDurationMin, setQuoteDurationMin] = useState<number>(90);

  // Keep quoteStartTime aligned with venue slotStepMin (backend requires multiple of slotStepMin)
  useEffect(() => {
    if (!startTimeOptions.includes(quoteStartTime)) {
      setQuoteStartTime(startTimeOptions.includes('16:00') ? '16:00' : (startTimeOptions[0] ?? '06:00'));
    }
  }, [startTimeOptions, quoteStartTime]);

  const quoteQuery = useOwnerPriceQuote(currentVenue?.id, {
    pitchType: quotePitchType,
    date: quoteDate,
    startTime: quoteStartTime,
    durationMin: quoteDurationMin,
  });

  // Add / Edit Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editingRule, setEditingRule] = useState<PriceRuleResponse | null>(null);
  const [formPitchType, setFormPitchType] = useState<PitchType>('FIVE');
  const [formWeekdays, setFormWeekdays] = useState<number[]>([1, 2, 3, 4, 5]);
  const [formStartTime, setFormStartTime] = useState<string>('06:00');
  const [formEndTime, setFormEndTime] = useState<string>('17:00');
  const [formPrice, setFormPrice] = useState<string>('300000');
  const [formLabel, setFormLabel] = useState<string>('Giờ thường');
  const [formFieldErrors, setFormFieldErrors] = useState<Record<string, string>>({});
  const [formBannerError, setFormBannerError] = useState<string | null>(null);
  const [formConflict, setFormConflict] = useState<PriceRuleConflictDetail | null>(null);

  // Delete confirmation modal
  const [pendingDeleteRule, setPendingDeleteRule] = useState<PriceRuleResponse | null>(null);

  // Close rule modal on Esc
  useEffect(() => {
    if (!modalOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !createRuleMutation.isPending && !updateRuleMutation.isPending) {
        setModalOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [modalOpen, createRuleMutation.isPending, updateRuleMutation.isPending]);

  // Reset modal when switching venue
  useEffect(() => {
    setModalOpen(false);
    setPendingDeleteRule(null);
  }, [currentVenue?.id]);

  const rulesByType = useMemo(() => {
    const grouped: Record<PitchType, PriceRuleResponse[]> = {
      FIVE: [],
      SEVEN: [],
      ELEVEN: [],
    };
    for (const rule of rulesQuery.data ?? []) {
      grouped[rule.pitchType].push(rule);
    }
    return grouped;
  }, [rulesQuery.data]);

  if (!currentVenue) {
    return null;
  }

  const activeRules = rulesByType[activePitchType];
  const coverage = coverageQuery.data;

  const openCreateModal = (defaultType?: PitchType) => {
    setEditingRule(null);
    setFormPitchType(defaultType ?? activePitchType);
    setFormWeekdays([1, 2, 3, 4, 5]);
    setFormStartTime('06:00');
    setFormEndTime('17:00');
    setFormPrice('300000');
    setFormLabel('Giờ thường');
    setFormFieldErrors({});
    setFormBannerError(null);
    setFormConflict(null);
    setModalOpen(true);
  };

  const openEditModal = (rule: PriceRuleResponse) => {
    setEditingRule(rule);
    setFormPitchType(rule.pitchType);
    setFormWeekdays([...rule.weekdays]);
    setFormStartTime(rule.startTime);
    setFormEndTime(rule.endTime);
    setFormPrice(String(rule.pricePerHour));
    setFormLabel(rule.label ?? '');
    setFormFieldErrors({});
    setFormBannerError(null);
    setFormConflict(null);
    setModalOpen(true);
  };

  const toggleFormWeekday = (day: number) => {
    setFormWeekdays((prev) => {
      const next = prev.includes(day) ? prev.filter((d) => d !== day) : [...prev, day];
      return next.sort((a, b) => a - b);
    });
    setFormFieldErrors((prev) => ({ ...prev, weekdays: '' }));
  };

  const handleSaveRule = async (event: React.FormEvent) => {
    event.preventDefault();
    setFormFieldErrors({});
    setFormBannerError(null);
    setFormConflict(null);

    const localErrors: Record<string, string> = {};
    if (formWeekdays.length === 0) {
      localErrors.weekdays = 'Vui lòng chọn ít nhất một thứ trong tuần';
    }
    if (timeHmToMinutes(formStartTime) >= timeHmToMinutes(formEndTime)) {
      localErrors.endTime = 'Giờ kết thúc phải sau giờ bắt đầu';
    }

    const parsedPrice = Number(formPrice);
    if (formPrice.trim() === '' || Number.isNaN(parsedPrice) || !Number.isInteger(parsedPrice)) {
      localErrors.pricePerHour = 'Vui lòng nhập số nguyên hợp lệ';
    } else if (parsedPrice < 0 || parsedPrice > 10_000_000) {
      localErrors.pricePerHour = 'Giá theo giờ phải từ 0 đến 10.000.000đ';
    } else if (parsedPrice % 1000 !== 0) {
      localErrors.pricePerHour = 'Giá theo giờ phải là bội số của 1.000đ';
    }

    if (formLabel.trim().length > 40) {
      localErrors.label = 'Nhãn tối đa 40 ký tự';
    }

    if (Object.keys(localErrors).length > 0) {
      setFormFieldErrors(localErrors);
      return;
    }

    const payload = {
      pitchType: formPitchType,
      weekdays: [...formWeekdays].sort((a, b) => a - b),
      startTime: formStartTime,
      endTime: formEndTime,
      pricePerHour: parsedPrice,
      label: formLabel.trim() || null,
    };

    try {
      if (editingRule) {
        await updateRuleMutation.mutateAsync({ ruleId: editingRule.id, payload });
        showToast('Đã cập nhật quy tắc giá', 'success');
      } else {
        await createRuleMutation.mutateAsync(payload);
        showToast('Đã thêm quy tắc giá mới', 'success');
      }
      setActivePitchType(formPitchType);
      setModalOpen(false);
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 409) {
        setFormBannerError(parsed.message);
        setFormConflict(parsed.conflict ?? null);
      } else if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        setFormFieldErrors(parsed.fieldErrors);
      } else {
        setFormBannerError(parsed.message);
      }
    }
  };

  const handleConfirmDeleteRule = async () => {
    if (!pendingDeleteRule) return;
    try {
      await deleteRuleMutation.mutateAsync(pendingDeleteRule.id);
      setPendingDeleteRule(null);
      showToast('Đã xóa quy tắc giá', 'success');
    } catch (error) {
      showToast(parseApiError(error).message, 'error');
    }
  };

  const isSavingRule = createRuleMutation.isPending || updateRuleMutation.isPending;
  const parsedFormPricePreview =
    formPrice.trim() !== '' && !Number.isNaN(Number(formPrice)) && Number(formPrice) >= 0
      ? formatVnd(Number(formPrice))
      : null;

  return (
    <div className="space-y-6">
      {/* Stitch B9 Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-4">
          <h2 className="text-2xl font-bold tracking-tight text-slate-900">Bảng giá theo khung giờ</h2>

          {/* 3 PitchType Filter Tabs */}
          <div
            role="tablist"
            aria-label="Lọc bảng giá theo loại sân"
            className="inline-flex items-center rounded-xl border border-slate-200 bg-slate-100 p-1"
          >
            {PITCH_TYPES.map((tab) => {
              const selected = activePitchType === tab.value;
              const count = rulesByType[tab.value].length;
              return (
                <button
                  key={tab.value}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  onClick={() => {
                    setActivePitchType(tab.value);
                    setQuotePitchType(tab.value);
                  }}
                  className={`inline-flex min-h-[40px] items-center gap-1.5 rounded-lg px-3.5 text-sm transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                    selected
                      ? 'bg-turf-700 font-bold text-white shadow-2xs'
                      : 'font-medium text-slate-600 hover:text-slate-900'
                  }`}
                >
                  <span>{tab.label}</span>
                  <span
                    className={`rounded-full px-1.5 py-0.5 text-[11px] font-bold tabular-nums ${
                      selected ? 'bg-white/20 text-white' : 'bg-slate-200 text-slate-700'
                    }`}
                  >
                    {count}
                  </span>
                </button>
              );
            })}
          </div>
        </div>

        <Button type="button" onClick={() => openCreateModal(activePitchType)}>
          <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
            <path strokeLinecap="round" d="M12 5v14M5 12h14" />
          </svg>
          <span>Thêm quy tắc giá</span>
        </Button>
      </div>

      {/* Coverage Banner (from GET /price-rules/coverage) */}
      {coverageQuery.isLoading ? (
        <div className="rounded-xl border border-slate-200 bg-white px-4 py-3 text-xs font-medium text-slate-500">
          Đang kiểm tra độ phủ bảng giá so với giờ mở cửa...
        </div>
      ) : coverage ? (
        !coverage.complete && coverage.gaps.length > 0 ? (
          <div
            role="alert"
            className="rounded-xl border border-peak-500/40 bg-peak-100/80 p-4 text-sm text-peak-800 shadow-2xs"
          >
            <div className="flex items-start gap-2.5">
              <svg className="mt-0.5 h-5 w-5 shrink-0 text-peak-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 9v4m0 4h.01M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z" />
              </svg>
              <div className="min-w-0 flex-1">
                <p className="font-bold">Chưa có giá cho các khung giờ sau:</p>
                <ul className="mt-2 grid grid-cols-1 gap-1.5 text-xs font-medium sm:grid-cols-2 lg:grid-cols-3">
                  {coverage.gaps.map((gap, idx) => (
                    <li
                      key={`${gap.pitchType}-${gap.weekday}-${gap.from}-${gap.to}-${idx}`}
                      className="rounded-lg border border-peak-500/30 bg-white/80 px-2.5 py-1.5 tabular-nums"
                    >
                      <span className="font-bold">{formatPitchType(gap.pitchType)}</span> ·{' '}
                      {formatWeekdayFull(gap.weekday)}: {gap.from} – {gap.to}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </div>
        ) : coverage.notes.length > 0 ? (
          <div
            role="status"
            className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-700"
          >
            <span>{coverage.notes.join(' ')}</span>
            <div className="flex items-center gap-3 text-xs font-semibold">
              <Link to="/owner/pitches" className="text-turf-700 hover:underline">
                Quản lý sân →
              </Link>
              <Link to="/owner/opening-hours" className="text-turf-700 hover:underline">
                Cài giờ mở cửa →
              </Link>
            </div>
          </div>
        ) : (
          <div
            role="status"
            aria-live="polite"
            className="flex items-center gap-2.5 rounded-xl border border-turf-200 bg-turf-50 px-4 py-3 text-sm font-semibold text-turf-800"
          >
            <svg className="h-5 w-5 shrink-0 text-turf-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
              <circle cx="12" cy="12" r="9" />
              <path strokeLinecap="round" strokeLinejoin="round" d="M8.5 12.5l2.5 2.5 4.5-5" />
            </svg>
            <span>Bảng giá đã phủ kín giờ mở cửa</span>
          </div>
        )
      ) : null}

      {/* Main 2-Column Layout (Stitch B9: Left 8 cols rules, Right 4 cols Quote Preview) */}
      <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
        {/* Left Column (8/12): Rules for Selected Pitch Type */}
        <div className="space-y-4 lg:col-span-8">
          {rulesQuery.isLoading ? (
            <LoadingSpinner label="Đang tải bảng giá..." />
          ) : rulesQuery.isError ? (
            <ErrorBanner
              title="Không thể tải danh sách quy tắc giá"
              message={parseApiError(rulesQuery.error).message}
              onRetry={() => void rulesQuery.refetch()}
            />
          ) : activeRules.length === 0 ? (
            <div className="space-y-4">
              <EmptyState
                title={`Chưa có quy tắc giá cho ${formatPitchType(activePitchType)}`}
                description="Thêm quy tắc theo ngày trong tuần và khung giờ để hệ thống tự động tính tiền khi khách đặt sân."
              />
              <div className="flex justify-center">
                <Button type="button" onClick={() => openCreateModal(activePitchType)}>
                  + Thêm quy tắc cho {formatPitchType(activePitchType)}
                </Button>
              </div>
            </div>
          ) : (
            activeRules.map((rule) => {
              const peak = isPeakPriceLabel(rule.label);
              return (
                <article
                  key={rule.id}
                  className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs transition hover:shadow-sm"
                >
                  <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
                    <div className="flex flex-wrap items-center gap-2.5">
                      <span
                        className={`inline-flex items-center rounded-full px-3 py-1 text-xs font-bold ${
                          peak
                            ? 'border border-peak-500/40 bg-peak-100 text-peak-800'
                            : 'bg-slate-100 text-slate-700'
                        }`}
                      >
                        {peak ? 'Cao điểm' : 'Thường'}
                      </span>
                      <span className="text-sm font-semibold text-slate-900">
                        {rule.label || formatWeekdays(rule.weekdays)}
                      </span>
                    </div>

                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        onClick={() => openEditModal(rule)}
                        className="inline-flex min-h-[38px] items-center rounded-lg px-3 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
                      >
                        Sửa
                      </button>
                      <button
                        type="button"
                        onClick={() => setPendingDeleteRule(rule)}
                        className="inline-flex min-h-[38px] items-center rounded-lg px-3 text-xs font-semibold text-red-600 transition hover:bg-red-50 focus-visible:ring-2 focus-visible:ring-red-600 focus-visible:outline-none"
                      >
                        Xóa
                      </button>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-4">
                    {/* 7 circular weekday chips */}
                    <div className="flex flex-wrap items-center gap-1.5" aria-label={formatWeekdays(rule.weekdays)}>
                      {ALL_WEEKDAYS.map((day) => {
                        const included = rule.weekdays.includes(day);
                        return (
                          <span
                            key={day}
                            className={`flex h-8 w-8 items-center justify-center rounded-full text-xs ${
                              included
                                ? 'bg-turf-700 font-bold text-white'
                                : 'bg-slate-100 font-medium text-slate-400'
                            }`}
                          >
                            {formatWeekdayShort(day)}
                          </span>
                        );
                      })}
                    </div>

                    {/* Time window + Price per hour */}
                    <div className="flex flex-wrap items-center gap-5 tabular-nums">
                      <div className="flex items-center gap-1.5 text-sm font-semibold text-slate-900">
                        <svg className="h-4 w-4 text-slate-400" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                          <circle cx="12" cy="12" r="9" />
                          <path strokeLinecap="round" strokeLinejoin="round" d="M12 7v5l3 2" />
                        </svg>
                        <span>
                          {rule.startTime} – {rule.endTime}
                        </span>
                      </div>
                      <div className="text-base font-extrabold text-turf-700">
                        {formatVnd(rule.pricePerHour)}{' '}
                        <span className="text-xs font-medium text-slate-500">/ giờ</span>
                      </div>
                    </div>
                  </div>
                </article>
              );
            })
          )}
        </div>

        {/* Right Column (4/12): Price Quote Preview Card (Stitch B9) */}
        <aside
          aria-labelledby="price-quote-heading"
          className="space-y-5 rounded-xl border border-slate-200 bg-white p-5 shadow-xs lg:sticky lg:top-24 lg:col-span-4"
        >
          <div className="flex items-center gap-2 border-b border-slate-200 pb-3">
            <svg className="h-5 w-5 text-turf-700" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <rect x="4" y="2" width="16" height="20" rx="2" />
              <path d="M8 6h8M8 10h2M14 10h2M8 14h2M14 14h2M8 18h8" />
            </svg>
            <h3 id="price-quote-heading" className="text-base font-bold text-slate-900">
              Xem trước giá
            </h3>
          </div>

          <div className="space-y-3.5">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label htmlFor="quote-pitch-type" className="block text-xs font-semibold text-slate-600">
                  Loại sân
                </label>
                <select
                  id="quote-pitch-type"
                  value={quotePitchType}
                  onChange={(e) => setQuotePitchType(e.target.value as PitchType)}
                  className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-2.5 text-sm font-medium text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
                >
                  {PITCH_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>
                      {t.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="quote-start-time" className="block text-xs font-semibold text-slate-600">
                  Giờ bắt đầu
                </label>
                <select
                  id="quote-start-time"
                  value={quoteStartTime}
                  onChange={(e) => setQuoteStartTime(e.target.value)}
                  className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-2.5 text-sm font-semibold text-slate-900 tabular-nums focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
                >
                  {quoteStartOptions.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div>
              <label htmlFor="quote-date" className="block text-xs font-semibold text-slate-600">
                Ngày đá (giờ Việt Nam)
              </label>
              <input
                id="quote-date"
                type="date"
                value={quoteDate}
                onChange={(e) => e.target.value && setQuoteDate(e.target.value)}
                className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 text-sm font-medium text-slate-900 tabular-nums focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
              />
            </div>

            <div>
              <span className="block text-xs font-semibold text-slate-600">Thời lượng</span>
              <div className="mt-1.5 grid grid-cols-3 gap-2">
                {QUOTE_DURATIONS.map((dur) => {
                  const selected = quoteDurationMin === dur;
                  return (
                    <button
                      key={dur}
                      type="button"
                      aria-pressed={selected}
                      onClick={() => setQuoteDurationMin(dur)}
                      className={`min-h-[44px] rounded-lg border text-xs font-semibold tabular-nums transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                        selected
                          ? 'border-turf-700 bg-turf-700 text-white'
                          : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      {dur} phút
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          {/* Quote Result */}
          {quoteQuery.isLoading ? (
            <div className="rounded-xl bg-slate-50 p-4 text-center text-xs font-medium text-slate-500">
              Đang tính giá...
            </div>
          ) : quoteQuery.isError ? (
            <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3.5 text-xs font-medium text-red-700">
              {parseApiError(quoteQuery.error).message}
            </div>
          ) : quoteQuery.data ? (
            quoteQuery.data.priceAvailable ? (
              <>
                <div className="space-y-2.5 rounded-xl bg-slate-50 p-4">
                  <p className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">
                    Chi tiết tính giá
                  </p>
                  {quoteQuery.data.segments.map((seg, i) => (
                    <div key={`${seg.from}-${seg.to}-${i}`} className="flex items-start justify-between gap-2 text-xs tabular-nums">
                      <div className="text-slate-600">
                        <span className="font-semibold text-slate-900">
                          {seg.from} – {seg.to}
                        </span>{' '}
                        ({seg.minutes} phút · {formatVnd(seg.pricePerHour)}/h
                        {seg.label ? ` · ${seg.label}` : ''})
                      </div>
                      <span className="shrink-0 font-bold text-slate-900">{formatVnd(seg.amount)}</span>
                    </div>
                  ))}
                </div>

                <div className="flex items-center justify-between border-t border-slate-200 pt-3">
                  <span className="text-sm font-bold text-slate-900">Tổng tiền dự kiến</span>
                  <span className="text-2xl font-black text-turf-700 tabular-nums">
                    {formatVnd(quoteQuery.data.total ?? 0)}
                  </span>
                </div>
              </>
            ) : (
              <div
                role="status"
                className="rounded-xl border border-peak-500/40 bg-peak-100/80 p-4 text-xs text-peak-800"
              >
                <p className="font-bold">Chưa có đủ bảng giá cho lượt này</p>
                <p className="mt-1">Các khoảng chưa được cấu hình giá:</p>
                <ul className="mt-1.5 list-disc space-y-0.5 pl-4 font-semibold tabular-nums">
                  {quoteQuery.data.missing.map((gap, i) => (
                    <li key={`${gap.from}-${gap.to}-${i}`}>
                      {gap.from} – {gap.to}
                    </li>
                  ))}
                </ul>
              </div>
            )
          ) : null}
        </aside>
      </div>

      {/* Add / Edit Price Rule Modal */}
      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/45 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="price-rule-modal-title"
          onClick={() => {
            if (!isSavingRule) setModalOpen(false);
          }}
        >
          <div
            className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-2xl border border-slate-200 bg-white p-6 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-5 flex items-center justify-between gap-2">
              <h3 id="price-rule-modal-title" className="text-lg font-bold text-slate-900">
                {editingRule ? 'Chỉnh sửa quy tắc giá' : 'Thêm quy tắc giá mới'}
              </h3>
              <button
                type="button"
                aria-label="Đóng hộp thoại"
                disabled={isSavingRule}
                onClick={() => setModalOpen(false)}
                className="inline-flex h-10 w-10 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 hover:text-slate-900"
              >
                <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            </div>

            {formBannerError && (
              <div
                role="alert"
                className="mb-4 rounded-xl border border-red-200 bg-red-50 p-3.5 text-sm text-red-700"
              >
                <p className="font-semibold">{formBannerError}</p>
                {formConflict && (
                  <p className="mt-1 text-xs">
                    Quy tắc xung đột #{formConflict.id}:{' '}
                    <strong>{formatWeekdays(formConflict.commonWeekdays)}</strong> ·{' '}
                    <span className="tabular-nums">
                      {formConflict.startTime} – {formConflict.endTime}
                    </span>
                    {formConflict.label ? ` (${formConflict.label})` : ''}
                  </p>
                )}
              </div>
            )}

            <form onSubmit={handleSaveRule} noValidate className="space-y-4">
              {/* Pitch type */}
              <div>
                <span className="block text-sm font-medium text-slate-700">Loại sân *</span>
                <div className="mt-1.5 grid grid-cols-3 gap-2">
                  {PITCH_TYPES.map((t) => {
                    const selected = formPitchType === t.value;
                    return (
                      <button
                        key={t.value}
                        type="button"
                        onClick={() => {
                          setFormPitchType(t.value);
                          setFormFieldErrors((prev) => ({ ...prev, pitchType: '' }));
                        }}
                        className={`min-h-[44px] rounded-lg border text-sm font-semibold transition ${
                          selected
                            ? 'border-turf-700 bg-turf-700 text-white'
                            : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                        }`}
                      >
                        {t.label}
                      </button>
                    );
                  })}
                </div>
                {formFieldErrors.pitchType && (
                  <p role="alert" className="mt-1 text-xs font-medium text-red-600">
                    {formFieldErrors.pitchType}
                  </p>
                )}
              </div>

              {/* Weekdays selector + quick presets */}
              <div>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-medium text-slate-700">Thứ áp dụng *</span>
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() => {
                        setFormWeekdays([1, 2, 3, 4, 5]);
                        setFormFieldErrors((prev) => ({ ...prev, weekdays: '' }));
                      }}
                      className="rounded-md bg-slate-100 px-2 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-200"
                    >
                      Thứ 2–6
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setFormWeekdays([6, 7]);
                        setFormFieldErrors((prev) => ({ ...prev, weekdays: '' }));
                      }}
                      className="rounded-md bg-slate-100 px-2 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-200"
                    >
                      Cuối tuần
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setFormWeekdays([1, 2, 3, 4, 5, 6, 7]);
                        setFormFieldErrors((prev) => ({ ...prev, weekdays: '' }));
                      }}
                      className="rounded-md bg-slate-100 px-2 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-200"
                    >
                      Cả tuần
                    </button>
                  </div>
                </div>

                <div className="mt-2 grid grid-cols-7 gap-1.5">
                  {ALL_WEEKDAYS.map((day) => {
                    const selected = formWeekdays.includes(day);
                    return (
                      <button
                        key={day}
                        type="button"
                        aria-pressed={selected}
                        onClick={() => toggleFormWeekday(day)}
                        className={`min-h-[44px] rounded-full border text-xs font-bold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                          selected
                            ? 'border-turf-700 bg-turf-700 text-white'
                            : 'border-slate-300 bg-white text-slate-600 hover:bg-slate-50'
                        }`}
                      >
                        {formatWeekdayShort(day)}
                      </button>
                    );
                  })}
                </div>
                {formFieldErrors.weekdays && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {formFieldErrors.weekdays}
                  </p>
                )}
              </div>

              {/* Start / End Time */}
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="rule-start-time" className="block text-sm font-medium text-slate-700">
                    Giờ bắt đầu *
                  </label>
                  <select
                    id="rule-start-time"
                    value={formStartTime}
                    aria-invalid={formFieldErrors.startTime ? 'true' : 'false'}
                    aria-describedby={formFieldErrors.startTime ? 'rule-start-time-error' : undefined}
                    onChange={(e) => {
                      setFormStartTime(e.target.value);
                      setFormFieldErrors((prev) => ({ ...prev, startTime: '', endTime: '' }));
                    }}
                    className={`mt-1.5 min-h-[44px] w-full rounded-lg border bg-white px-3 text-sm font-medium tabular-nums focus:ring-2 focus:outline-none ${
                      formFieldErrors.startTime
                        ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                        : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                    }`}
                  >
                    {!startTimeOptions.includes(formStartTime) && (
                      <option value={formStartTime}>{formStartTime}</option>
                    )}
                    {startTimeOptions.map((t) => (
                      <option key={t} value={t}>
                        {t}
                      </option>
                    ))}
                  </select>
                  {formFieldErrors.startTime && (
                    <p id="rule-start-time-error" role="alert" className="mt-1 text-xs font-medium text-red-600">
                      {formFieldErrors.startTime}
                    </p>
                  )}
                </div>

                <div>
                  <label htmlFor="rule-end-time" className="block text-sm font-medium text-slate-700">
                    Giờ kết thúc *
                  </label>
                  <select
                    id="rule-end-time"
                    value={formEndTime}
                    aria-invalid={formFieldErrors.endTime ? 'true' : 'false'}
                    aria-describedby={formFieldErrors.endTime ? 'rule-end-time-error' : undefined}
                    onChange={(e) => {
                      setFormEndTime(e.target.value);
                      setFormFieldErrors((prev) => ({ ...prev, endTime: '' }));
                    }}
                    className={`mt-1.5 min-h-[44px] w-full rounded-lg border bg-white px-3 text-sm font-medium tabular-nums focus:ring-2 focus:outline-none ${
                      formFieldErrors.endTime
                        ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                        : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                    }`}
                  >
                    {!endTimeOptions.includes(formEndTime) && (
                      <option value={formEndTime}>{formEndTime}</option>
                    )}
                    {endTimeOptions.map((t) => (
                      <option key={t} value={t}>
                        {t}
                      </option>
                    ))}
                  </select>
                  {formFieldErrors.endTime && (
                    <p id="rule-end-time-error" role="alert" className="mt-1 text-xs font-medium text-red-600">
                      {formFieldErrors.endTime}
                    </p>
                  )}
                </div>
              </div>

              {/* Price per hour */}
              <div>
                <label htmlFor="rule-price" className="block text-sm font-medium text-slate-700">
                  Giá mỗi giờ (VNĐ) *
                </label>
                <input
                  id="rule-price"
                  type="number"
                  step={1000}
                  min={0}
                  max={10000000}
                  value={formPrice}
                  onChange={(e) => {
                    setFormPrice(e.target.value);
                    setFormFieldErrors((prev) => ({ ...prev, pricePerHour: '' }));
                  }}
                  className={`mt-1.5 min-h-[44px] w-full rounded-lg border px-3.5 text-sm font-semibold tabular-nums focus:ring-2 focus:outline-none ${
                    formFieldErrors.pricePerHour
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                      : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                  }`}
                />
                {formFieldErrors.pricePerHour ? (
                  <p role="alert" className="mt-1 text-xs font-medium text-red-600">
                    {formFieldErrors.pricePerHour}
                  </p>
                ) : (
                  <p className="mt-1 text-xs text-slate-500 tabular-nums">
                    Bội số của 1.000đ (0đ = miễn phí)
                    {parsedFormPricePreview ? ` · Hiển thị: ${parsedFormPricePreview} / giờ` : ''}
                  </p>
                )}
              </div>

              {/* Label + quick suggestions */}
              <div>
                <label htmlFor="rule-label" className="block text-sm font-medium text-slate-700">
                  Nhãn (tùy chọn)
                </label>
                <input
                  id="rule-label"
                  type="text"
                  maxLength={40}
                  placeholder="Ví dụ: Giờ thường, Giờ cao điểm..."
                  value={formLabel}
                  onChange={(e) => {
                    setFormLabel(e.target.value);
                    setFormFieldErrors((prev) => ({ ...prev, label: '' }));
                  }}
                  className={`mt-1.5 min-h-[44px] w-full rounded-lg border px-3.5 text-sm text-slate-900 focus:ring-2 focus:outline-none ${
                    formFieldErrors.label
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                      : 'border-slate-300 focus:border-turf-700 focus:ring-turf-100'
                  }`}
                />
                <div className="mt-2 flex flex-wrap items-center gap-1.5">
                  <span className="text-[11px] text-slate-500">Gợi ý:</span>
                  {LABEL_SUGGESTIONS.map((suggestion) => (
                    <button
                      key={suggestion}
                      type="button"
                      onClick={() => setFormLabel(suggestion)}
                      className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold transition ${
                        isPeakPriceLabel(suggestion)
                          ? 'border-peak-500/40 bg-peak-100 text-peak-800 hover:bg-peak-100/80'
                          : 'border-slate-200 bg-slate-100 text-slate-700 hover:bg-slate-200'
                      }`}
                    >
                      {suggestion}
                    </button>
                  ))}
                </div>
                {formFieldErrors.label && (
                  <p role="alert" className="mt-1 text-xs font-medium text-red-600">
                    {formFieldErrors.label}
                  </p>
                )}
              </div>

              <div className="flex flex-col-reverse gap-2.5 border-t border-slate-100 pt-4 sm:flex-row sm:justify-end">
                <Button
                  type="button"
                  variant="secondary"
                  disabled={isSavingRule}
                  onClick={() => setModalOpen(false)}
                >
                  Hủy
                </Button>
                <Button type="submit" loading={isSavingRule}>
                  {editingRule
                    ? isSavingRule
                      ? 'Đang lưu...'
                      : 'Lưu quy tắc'
                    : isSavingRule
                      ? 'Đang thêm...'
                      : 'Thêm quy tắc'}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Delete Rule Confirm Modal */}
      <ConfirmModal
        open={Boolean(pendingDeleteRule)}
        title="Xóa quy tắc giá?"
        description={
          pendingDeleteRule ? (
            <p>
              Bạn có chắc muốn xóa quy tắc{' '}
              <strong className="text-slate-900">
                {formatPitchType(pendingDeleteRule.pitchType)} ·{' '}
                {formatWeekdays(pendingDeleteRule.weekdays)} ({pendingDeleteRule.startTime} –{' '}
                {pendingDeleteRule.endTime})
              </strong>
              ? Các lượt đặt cũ đã lưu giá riêng nên không bị ảnh hưởng.
            </p>
          ) : null
        }
        confirmLabel="Xóa quy tắc"
        danger
        loading={deleteRuleMutation.isPending}
        onConfirm={() => void handleConfirmDeleteRule()}
        onClose={() => setPendingDeleteRule(null)}
      />
    </div>
  );
}
