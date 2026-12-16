import { useEffect, useRef, useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { checkSlugAvailable, createOwnerVenue } from '../api/owner';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { useToast } from '../components/ui/Toast';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import {
  ALLOWED_SLOT_STEPS,
  createVenueSchema,
  DEFAULT_VENUE_POLICIES,
  type CreateVenueFormValues,
} from '../schemas/venue';
import { isReservedSlug, isValidSlugFormat, normalizeSlug, slugify } from '../utils/slugify';

type SlugCheckState =
  | { status: 'idle' }
  | { status: 'checking' }
  | { status: 'available' }
  | { status: 'unavailable'; reason: 'TAKEN' | 'RESERVED' | 'INVALID' }
  | { status: 'error' };

const POLICY_FIELD_KEYS = new Set([
  'slotStepMin',
  'minNoticeMin',
  'maxAdvanceDays',
  'cancelBeforeHours',
  'maxPendingPerPhone',
]);

export function OwnerVenueCreatePage() {
  const navigate = useNavigate();
  const { venues, upsertVenueInCache } = useCurrentVenue();
  const { showToast } = useToast();

  const isFirstVenue = venues.length === 0;
  const formSectionRef = useRef<HTMLElement | null>(null);
  const slugRequestSeq = useRef(0);

  const [slugManuallyEdited, setSlugManuallyEdited] = useState(false);
  const [slugCheck, setSlugCheck] = useState<SlugCheckState>({ status: 'idle' });
  const [showAdvancedPolicy, setShowAdvancedPolicy] = useState(false);
  const [formBannerError, setFormBannerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    setError,
    clearErrors,
    setFocus,
    formState: { errors, isSubmitting },
  } = useForm<CreateVenueFormValues>({
    resolver: zodResolver(createVenueSchema),
    defaultValues: {
      name: '',
      slug: '',
      address: '',
      phone: '',
      ...DEFAULT_VENUE_POLICIES,
    },
  });

  const watchedName = watch('name');
  const watchedSlug = watch('slug');
  const normalizedSlug = normalizeSlug(watchedSlug ?? '');
  const origin = typeof window !== 'undefined' ? window.location.origin : '';

  // Auto-suggest slug from venue name until the owner edits slug manually
  useEffect(() => {
    if (slugManuallyEdited) return;
    const suggested = slugify(watchedName ?? '');
    setValue('slug', suggested, { shouldValidate: false, shouldDirty: Boolean(suggested) });
  }, [watchedName, slugManuallyEdited, setValue]);

  // Debounced availability check (~400ms) when slug stops changing
  useEffect(() => {
    if (!normalizedSlug) {
      setSlugCheck({ status: 'idle' });
      return;
    }

    if (isReservedSlug(normalizedSlug)) {
      setSlugCheck({ status: 'unavailable', reason: 'RESERVED' });
      return;
    }

    if (!isValidSlugFormat(normalizedSlug)) {
      setSlugCheck({ status: 'unavailable', reason: 'INVALID' });
      return;
    }

    setSlugCheck({ status: 'checking' });
    const reqId = ++slugRequestSeq.current;

    const timer = window.setTimeout(async () => {
      try {
        const res = await checkSlugAvailable(normalizedSlug);
        if (slugRequestSeq.current !== reqId) return;
        if (res.available) {
          setSlugCheck({ status: 'available' });
        } else {
          setSlugCheck({
            status: 'unavailable',
            reason: res.reason ?? 'TAKEN',
          });
        }
      } catch {
        if (slugRequestSeq.current !== reqId) return;
        setSlugCheck({ status: 'error' });
      }
    }, 400);

    return () => window.clearTimeout(timer);
  }, [normalizedSlug]);

  // Auto-open advanced policies section if any policy field fails validation
  useEffect(() => {
    const hasPolicyError = Object.keys(errors).some((key) => POLICY_FIELD_KEYS.has(key));
    if (hasPolicyError) {
      setShowAdvancedPolicy(true);
    }
  }, [errors]);

  const handleJumpToForm = () => {
    formSectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    window.setTimeout(() => setFocus('name'), 220);
  };

  const handleResetSlugFromName = () => {
    setSlugManuallyEdited(false);
    const suggested = slugify(watchedName ?? '');
    setValue('slug', suggested, { shouldValidate: true, shouldDirty: true });
    clearErrors('slug');
  };

  const slugField = register('slug', {
    onChange: (event) => {
      const nextVal = String(event.target.value ?? '');
      if (nextVal.trim() === '') {
        setSlugManuallyEdited(false);
      } else {
        setSlugManuallyEdited(true);
      }
      clearErrors('slug');
    },
  });

  const onSubmit = handleSubmit(async (values) => {
    setFormBannerError(null);
    try {
      const created = await createOwnerVenue({
        name: values.name,
        slug: values.slug,
        address: values.address,
        phone: values.phone,
        slotStepMin: values.slotStepMin,
        minNoticeMin: values.minNoticeMin,
        maxAdvanceDays: values.maxAdvanceDays,
        cancelBeforeHours: values.cancelBeforeHours,
        maxPendingPerPhone: values.maxPendingPerPhone,
      });
      upsertVenueInCache(created, true);
      showToast('Đã tạo cụm sân', 'success');
      navigate('/owner/settings', { replace: true });
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 409) {
        setSlugCheck({ status: 'unavailable', reason: 'TAKEN' });
        setError('slug', {
          type: 'server',
          message: parsed.message || 'Slug đã được sử dụng, vui lòng chọn slug khác',
        });
        return;
      }
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        let mappedAny = false;
        let hasPolicyServerError = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (
            field === 'name' ||
            field === 'slug' ||
            field === 'address' ||
            field === 'phone' ||
            field === 'slotStepMin' ||
            field === 'minNoticeMin' ||
            field === 'maxAdvanceDays' ||
            field === 'cancelBeforeHours' ||
            field === 'maxPendingPerPhone'
          ) {
            setError(field, { type: 'server', message: msg });
            mappedAny = true;
            if (POLICY_FIELD_KEYS.has(field)) {
              hasPolicyServerError = true;
            }
          }
        }
        if (hasPolicyServerError) {
          setShowAdvancedPolicy(true);
        }
        if (!mappedAny) {
          setFormBannerError(parsed.message);
        }
        return;
      }
      setFormBannerError(parsed.message);
    }
  });

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {/* Stitch B10: Onboarding 3-step empty state for owners without any venue yet */}
      {isFirstVenue ? (
        <section
          aria-labelledby="onboarding-heading"
          className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8"
        >
          <div className="mx-auto max-w-xl text-center">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-turf-100 text-turf-700">
              <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                <rect x="3" y="5" width="18" height="14" rx="2" />
                <path d="M12 5v14M3 9h3v6H3M21 9h-3v6h3" />
                <circle cx="12" cy="12" r="2.2" />
              </svg>
            </div>
            <h2 id="onboarding-heading" className="mt-4 text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
              Chào mừng bạn! Khởi tạo cụm sân trong 3 bước
            </h2>
            <p className="mt-2 text-sm leading-relaxed text-slate-600">
              Tài khoản của bạn chưa có cụm sân nào. Hoàn tất bước tạo cụm sân bên dưới để nhận link đặt sân công khai và mã QR ngay lập tức.
            </p>
          </div>

          <div className="mt-7 grid grid-cols-1 gap-4 md:grid-cols-3">
            {/* Step 1 - Active */}
            <div className="flex flex-col justify-between rounded-xl border-2 border-turf-700 bg-turf-50/70 p-5">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex rounded-full bg-turf-700 px-2.5 py-0.5 text-xs font-bold text-white">
                    Bước 1
                  </span>
                  <span className="text-xs font-bold text-turf-700">Cần làm ngay</span>
                </div>
                <h3 className="mt-3 text-base font-bold text-slate-900">Tạo cụm sân đầu tiên</h3>
                <p className="mt-1.5 text-sm leading-relaxed text-slate-600">
                  Nhập tên cụm sân, đường dẫn đặt sân công khai, địa chỉ và số điện thoại liên hệ.
                </p>
              </div>
              <Button type="button" fullWidth className="mt-5" onClick={handleJumpToForm}>
                + Bắt đầu tạo cụm sân
              </Button>
            </div>

            {/* Step 2 */}
            <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-600">
                    Bước 2
                  </span>
                </div>
                <h3 className="mt-3 text-base font-bold text-slate-900">Thêm sân &amp; giờ mở cửa</h3>
                <p className="mt-1.5 text-sm leading-relaxed text-slate-600">
                  Khai báo các sân 5, sân 7, sân 11 và khung giờ hoạt động 7 ngày trong tuần (ví dụ 06:00 – 24:00).
                </p>
              </div>
              <span className="mt-5 inline-flex min-h-[44px] w-full items-center justify-center rounded-lg border border-slate-200 bg-slate-50 px-3 text-xs font-semibold text-slate-500">
                Thực hiện sau Bước 1
              </span>
            </div>

            {/* Step 3 */}
            <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-600">
                    Bước 3
                  </span>
                </div>
                <h3 className="mt-3 text-base font-bold text-slate-900">Cấu hình bảng giá</h3>
                <p className="mt-1.5 text-sm leading-relaxed text-slate-600">
                  Đặt đơn giá theo loại sân, ngày trong tuần và khung giờ thường / giờ cao điểm.
                </p>
              </div>
              <span className="mt-5 inline-flex min-h-[44px] w-full items-center justify-center rounded-lg border border-slate-200 bg-slate-50 px-3 text-xs font-semibold text-slate-500">
                Thực hiện sau Bước 2
              </span>
            </div>
          </div>
        </section>
      ) : (
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-2xl font-bold tracking-tight text-slate-900">Tạo cụm sân mới</h2>
            <p className="mt-1 text-sm text-slate-600">
              Thêm cơ sở mới vào tài khoản quản lý của bạn với đường dẫn đặt sân riêng.
            </p>
          </div>
          <Link
            to="/owner/settings"
            className="inline-flex min-h-[44px] items-center rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-700 transition hover:bg-slate-50"
          >
            Quay lại cài đặt
          </Link>
        </div>
      )}

      {/* Venue creation form */}
      <section
        ref={formSectionRef}
        aria-labelledby="create-venue-form-heading"
        className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8"
      >
        <div className="mb-6">
          <h3 id="create-venue-form-heading" className="text-lg font-bold text-slate-900">
            Thông tin cụm sân
          </h3>
          <p className="mt-1 text-sm text-slate-600">
            Thông tin này sẽ hiển thị trực tiếp trên trang đặt sân công khai dành cho khách hàng.
          </p>
        </div>

        {formBannerError && (
          <div
            role="alert"
            className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700"
          >
            {formBannerError}
          </div>
        )}

        <form onSubmit={onSubmit} noValidate className="space-y-5">
          <Input
            id="create-venue-name"
            label="Tên cụm sân *"
            type="text"
            autoFocus={!isFirstVenue}
            placeholder="Ví dụ: Sân Bóng Mini Hòa Bình"
            error={errors.name?.message}
            {...register('name')}
          />

          {/* Slug field with live preview, debounced availability status, and immutability warning */}
          <div>
            <div className="flex items-center justify-between gap-2">
              <label htmlFor="create-venue-slug" className="block text-sm font-medium text-slate-700">
                Slug đường dẫn công khai <span className="text-red-600">*</span>
              </label>
              {slugManuallyEdited && watchedName?.trim() && (
                <button
                  type="button"
                  onClick={handleResetSlugFromName}
                  className="text-xs font-semibold text-turf-700 hover:text-turf-800 hover:underline"
                >
                  Tạo lại từ tên sân
                </button>
              )}
            </div>

            <div
              className={`mt-1.5 flex overflow-hidden rounded-lg border bg-white transition focus-within:ring-2 ${
                errors.slug
                  ? 'border-red-500 focus-within:border-red-600 focus-within:ring-red-200'
                  : 'border-slate-300 focus-within:border-turf-700 focus-within:ring-turf-100'
              }`}
            >
              <span className="hidden items-center border-r border-slate-200 bg-slate-50 px-3 text-xs font-medium text-slate-500 sm:inline-flex">
                /v/
              </span>
              <input
                id="create-venue-slug"
                type="text"
                autoComplete="off"
                spellCheck={false}
                placeholder="san-bong-mini-hoa-binh"
                aria-invalid={errors.slug ? 'true' : 'false'}
                aria-describedby={errors.slug ? 'create-venue-slug-error' : 'create-venue-slug-preview'}
                className="min-h-[44px] w-full bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none"
                {...slugField}
              />
            </div>

            {errors.slug && (
              <p id="create-venue-slug-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                {errors.slug.message}
              </p>
            )}

            {/* Preview + availability check indicator */}
            <div id="create-venue-slug-preview" className="mt-2 space-y-1.5">
              <p className="text-xs font-medium text-slate-600">
                Xem trước link:{' '}
                <span className="font-semibold text-turf-700 break-all">
                  {origin}/v/{normalizedSlug || 'ten-cum-san'}
                </span>
              </p>

              <div aria-live="polite" className="min-h-[20px]">
                {slugCheck.status === 'checking' && (
                  <p className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500">
                    <span className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-slate-300 border-t-turf-700" />
                    Đang kiểm tra đường dẫn...
                  </p>
                )}
                {slugCheck.status === 'available' && (
                  <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-turf-700">
                    <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                      <circle cx="12" cy="12" r="9" />
                      <path strokeLinecap="round" strokeLinejoin="round" d="M8.5 12.5l2.5 2.5 4.5-5" />
                    </svg>
                    Đường dẫn này dùng được
                  </p>
                )}
                {slugCheck.status === 'unavailable' && slugCheck.reason === 'TAKEN' && (
                  <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-red-600">
                    <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                      <circle cx="12" cy="12" r="9" />
                      <path strokeLinecap="round" d="M15 9l-6 6M9 9l6 6" />
                    </svg>
                    Đường dẫn này đã có người dùng, vui lòng chọn tên khác
                  </p>
                )}
                {slugCheck.status === 'unavailable' && slugCheck.reason === 'RESERVED' && (
                  <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-red-600">
                    <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                      <circle cx="12" cy="12" r="9" />
                      <path strokeLinecap="round" d="M12 8v5M12 16h.01" />
                    </svg>
                    Slug này được hệ thống dành riêng, vui lòng chọn slug khác
                  </p>
                )}
                {slugCheck.status === 'unavailable' && slugCheck.reason === 'INVALID' && (
                  <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-red-600">
                    <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                      <circle cx="12" cy="12" r="9" />
                      <path strokeLinecap="round" d="M12 8v5M12 16h.01" />
                    </svg>
                    Slug không hợp lệ (chỉ gồm chữ thường, số và dấu gạch ngang, 3–60 ký tự)
                  </p>
                )}
                {slugCheck.status === 'error' && (
                  <p className="text-xs font-medium text-peak-800">
                    Không thể kiểm tra nhanh lúc này; hệ thống sẽ kiểm tra lại khi bạn lưu.
                  </p>
                )}
              </div>

              <div className="flex items-start gap-2 rounded-lg border border-peak-500/40 bg-peak-100 px-3 py-2 text-xs font-medium text-peak-800">
                <svg className="mt-0.5 h-4 w-4 shrink-0 text-peak-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <path strokeLinecap="round" strokeLinejoin="round" d="M12 9v4m0 4h.01M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z" />
                </svg>
                <span>
                  <strong>Link không thể đổi sau khi tạo.</strong> Hãy chọn slug ngắn gọn, dễ nhớ để in lên mã QR tại sân.
                </span>
              </div>
            </div>
          </div>

          <Input
            id="create-venue-address"
            label="Địa chỉ *"
            type="text"
            placeholder="Ví dụ: 123 Nguyễn Trãi, Thanh Xuân, Hà Nội"
            error={errors.address?.message}
            {...register('address')}
          />

          <Input
            id="create-venue-phone"
            label="Số điện thoại liên hệ *"
            type="tel"
            inputMode="tel"
            autoComplete="tel"
            placeholder="0901 234 567"
            hint="Hỗ trợ định dạng 0901 234 567 hoặc +84 901 234 567"
            error={errors.phone?.message}
            {...register('phone')}
          />

          {/* Collapsible Advanced Policies */}
          <div className="rounded-xl border border-slate-200 bg-slate-50/70">
            <button
              type="button"
              aria-expanded={showAdvancedPolicy}
              aria-controls="advanced-policies-panel"
              onClick={() => setShowAdvancedPolicy((prev) => !prev)}
              className="flex min-h-[48px] w-full items-center justify-between gap-3 px-4 py-3 text-left transition hover:bg-slate-100/70 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <div>
                <p className="text-sm font-semibold text-slate-900">Chính sách (nâng cao)</p>
                <p className="text-xs text-slate-500">
                  Mặc định: bước 30 phút · đặt trước tối thiểu 60 phút · tối đa 30 ngày · hủy trước 24 giờ · tối đa 3 lượt/SĐT
                </p>
              </div>
              <svg
                className={`h-5 w-5 shrink-0 text-slate-500 transition-transform ${showAdvancedPolicy ? 'rotate-180' : ''}`}
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
              >
                <path strokeLinecap="round" strokeLinejoin="round" d="M6 9l6 6 6-6" />
              </svg>
            </button>

            {showAdvancedPolicy && (
              <div id="advanced-policies-panel" className="border-t border-slate-200 bg-white p-4 sm:p-5">
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                  <div>
                    <label htmlFor="create-slot-step" className="block text-sm font-medium text-slate-700">
                      Bước khung giờ
                    </label>
                    <select
                      id="create-slot-step"
                      aria-invalid={errors.slotStepMin ? 'true' : 'false'}
                      aria-describedby={errors.slotStepMin ? 'create-slot-step-error' : undefined}
                      className="mt-1.5 min-h-[44px] w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-turf-700 focus:ring-2 focus:ring-turf-100 focus:outline-none"
                      {...register('slotStepMin', { valueAsNumber: true })}
                    >
                      {ALLOWED_SLOT_STEPS.map((step) => (
                        <option key={step} value={step}>
                          {step} phút
                        </option>
                      ))}
                    </select>
                    {errors.slotStepMin && (
                      <p id="create-slot-step-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                        {errors.slotStepMin.message}
                      </p>
                    )}
                  </div>

                  <Input
                    id="create-cancel-hours"
                    label="Hủy trước (giờ)"
                    type="number"
                    min={0}
                    hint="Số giờ trước giờ đá khách được tự hủy"
                    error={errors.cancelBeforeHours?.message}
                    {...register('cancelBeforeHours', { valueAsNumber: true })}
                  />

                  <Input
                    id="create-min-notice"
                    label="Đặt trước tối thiểu (phút)"
                    type="number"
                    min={0}
                    hint="Ví dụ: 60 phút trước khi đá"
                    error={errors.minNoticeMin?.message}
                    {...register('minNoticeMin', { valueAsNumber: true })}
                  />

                  <Input
                    id="create-max-advance"
                    label="Đặt trước tối đa (ngày)"
                    type="number"
                    min={1}
                    max={180}
                    hint="Từ 1 đến 180 ngày"
                    error={errors.maxAdvanceDays?.message}
                    {...register('maxAdvanceDays', { valueAsNumber: true })}
                  />

                  <Input
                    id="create-max-pending"
                    label="Lượt chờ tối đa / SĐT"
                    type="number"
                    min={1}
                    hint="Chống đặt giữ chỗ hàng loạt"
                    error={errors.maxPendingPerPhone?.message}
                    {...register('maxPendingPerPhone', { valueAsNumber: true })}
                  />
                </div>
              </div>
            )}
          </div>

          <div className="flex flex-col-reverse gap-3 pt-2 sm:flex-row sm:justify-end">
            {!isFirstVenue && (
              <Button type="button" variant="secondary" onClick={() => navigate('/owner/settings')}>
                Hủy
              </Button>
            )}
            <Button type="submit" loading={isSubmitting} disabled={slugCheck.status === 'checking'}>
              {isSubmitting ? 'Đang tạo cụm sân...' : 'Tạo cụm sân'}
            </Button>
          </div>
        </form>
      </section>
    </div>
  );
}
