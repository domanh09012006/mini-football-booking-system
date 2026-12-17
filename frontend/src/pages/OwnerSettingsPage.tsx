import { useEffect, useRef, useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { QRCodeCanvas } from 'qrcode.react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router-dom';
import { parseApiError } from '../api/client';
import { updateOwnerVenue } from '../api/owner';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { useToast } from '../components/ui/Toast';
import { VenueOnboardingCard } from '../components/VenueOnboardingCard';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import {
  ALLOWED_SLOT_STEPS,
  updateVenueSchema,
  type UpdateVenueFormValues,
} from '../schemas/venue';
import { formatPhoneDisplay } from '../utils/phone';

export function OwnerSettingsPage() {
  const { currentVenue, upsertVenueInCache } = useCurrentVenue();
  const { showToast } = useToast();

  const qrContainerRef = useRef<HTMLDivElement | null>(null);
  const [copied, setCopied] = useState(false);
  const [formBannerError, setFormBannerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<UpdateVenueFormValues>({
    resolver: zodResolver(updateVenueSchema),
    defaultValues: {
      name: currentVenue?.name ?? '',
      address: currentVenue?.address ?? '',
      phone: formatPhoneDisplay(currentVenue?.phone),
      slotStepMin: currentVenue?.slotStepMin ?? 30,
      minNoticeMin: currentVenue?.minNoticeMin ?? 60,
      maxAdvanceDays: currentVenue?.maxAdvanceDays ?? 30,
      cancelBeforeHours: currentVenue?.cancelBeforeHours ?? 24,
      maxPendingPerPhone: currentVenue?.maxPendingPerPhone ?? 3,
    },
  });

  // Sync form whenever currentVenue switches or updates
  useEffect(() => {
    if (!currentVenue) return;
    reset({
      name: currentVenue.name,
      address: currentVenue.address ?? '',
      phone: formatPhoneDisplay(currentVenue.phone),
      slotStepMin: currentVenue.slotStepMin,
      minNoticeMin: currentVenue.minNoticeMin,
      maxAdvanceDays: currentVenue.maxAdvanceDays,
      cancelBeforeHours: currentVenue.cancelBeforeHours,
      maxPendingPerPhone: currentVenue.maxPendingPerPhone,
    });
    setFormBannerError(null);
  }, [currentVenue, reset]);

  if (!currentVenue) {
    return null;
  }

  const publicUrl = `${window.location.origin}/v/${currentVenue.slug}`;

  const handleCopyLink = async () => {
    try {
      if (navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(publicUrl);
      } else {
        const tempInput = document.createElement('textarea');
        tempInput.value = publicUrl;
        tempInput.style.position = 'fixed';
        tempInput.style.opacity = '0';
        document.body.appendChild(tempInput);
        tempInput.select();
        document.execCommand('copy');
        document.body.removeChild(tempInput);
      }
      setCopied(true);
      showToast('Đã sao chép link đặt sân', 'success');
      window.setTimeout(() => setCopied(false), 2500);
    } catch {
      showToast('Không thể sao chép tự động, vui lòng sao chép thủ công', 'error');
    }
  };

  const handleDownloadQrPng = () => {
    const qrCanvas = qrContainerRef.current?.querySelector('canvas');
    if (!qrCanvas) {
      showToast('Không tìm thấy mã QR để tải xuống', 'error');
      return;
    }

    // Export a crisp printable PNG card (QR + venue name + booking link)
    const exportWidth = 640;
    const exportHeight = 760;
    const outCanvas = document.createElement('canvas');
    outCanvas.width = exportWidth;
    outCanvas.height = exportHeight;
    const ctx = outCanvas.getContext('2d');

    let dataUrl: string;
    if (ctx) {
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, exportWidth, exportHeight);

      ctx.strokeStyle = '#e2e8f0';
      ctx.lineWidth = 4;
      ctx.strokeRect(16, 16, exportWidth - 32, exportHeight - 32);

      ctx.fillStyle = '#15803d';
      ctx.font = 'bold 28px "Be Vietnam Pro", sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText('QUÉT MÃ ĐẶT SÂN ONLINE', exportWidth / 2, 74);

      const qrSize = 460;
      const qrX = (exportWidth - qrSize) / 2;
      const qrY = 104;
      ctx.imageSmoothingEnabled = false;
      ctx.drawImage(qrCanvas, qrX, qrY, qrSize, qrSize);

      ctx.fillStyle = '#0f172a';
      ctx.font = 'bold 26px "Be Vietnam Pro", sans-serif';
      ctx.fillText(currentVenue.name, exportWidth / 2, 624, exportWidth - 80);

      ctx.fillStyle = '#475569';
      ctx.font = '500 20px "Be Vietnam Pro", sans-serif';
      ctx.fillText(publicUrl, exportWidth / 2, 668, exportWidth - 80);

      if (currentVenue.phone) {
        ctx.fillStyle = '#15803d';
        ctx.font = '600 20px "Be Vietnam Pro", sans-serif';
        ctx.fillText(`Hotline: ${formatPhoneDisplay(currentVenue.phone)}`, exportWidth / 2, 708);
      }

      dataUrl = outCanvas.toDataURL('image/png');
    } else {
      dataUrl = qrCanvas.toDataURL('image/png');
    }

    const link = document.createElement('a');
    link.href = dataUrl;
    link.download = `qr-${currentVenue.slug}.png`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    showToast('Đã tải mã QR (PNG)', 'success');
  };

  const onSubmit = handleSubmit(async (values) => {
    setFormBannerError(null);
    try {
      const updated = await updateOwnerVenue(currentVenue.id, {
        name: values.name,
        address: values.address,
        phone: values.phone,
        slotStepMin: values.slotStepMin,
        minNoticeMin: values.minNoticeMin,
        maxAdvanceDays: values.maxAdvanceDays,
        cancelBeforeHours: values.cancelBeforeHours,
        maxPendingPerPhone: values.maxPendingPerPhone,
      });
      upsertVenueInCache(updated, false);
      showToast('Đã lưu cài đặt cụm sân', 'success');
    } catch (error) {
      const parsed = parseApiError(error);
      if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        let mappedAny = false;
        for (const [field, msg] of Object.entries(parsed.fieldErrors)) {
          if (
            field === 'name' ||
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
          }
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
    <div className="space-y-6">
      {/* Page Header (Stitch B6) */}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-slate-900">Cài đặt cụm sân</h2>
          <p className="mt-1 text-sm text-slate-600">
            Thông tin hiển thị trên trang đặt sân của khách và chính sách đặt/hủy.
          </p>
        </div>
        <Link
          to="/owner/venues/new"
          className="inline-flex min-h-[44px] items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50"
        >
          <span>+ Thêm cụm sân</span>
        </Link>
      </div>

      {/* Post-creation 3-step onboarding checklist (auto-hides once all 3 steps are done) */}
      <VenueOnboardingCard
        venueId={currentVenue.id}
        venueName={currentVenue.name}
        compact
      />

      {/* Stitch B6 2-Column Layout */}
      <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-3">
        {/* Left Column (2fr): Settings Form */}
        <section
          aria-labelledby="venue-general-heading"
          className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs lg:col-span-2"
        >
          {formBannerError && (
            <div
              role="alert"
              className="mb-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700"
            >
              {formBannerError}
            </div>
          )}

          <form onSubmit={onSubmit} noValidate className="space-y-6">
            {/* Group: Thông tin chung */}
            <div>
              <h3 id="venue-general-heading" className="mb-4 text-base font-bold text-slate-900">
                Thông tin chung
              </h3>
              <div className="space-y-4">
                <Input
                  id="settings-venue-name"
                  label="Tên cụm sân *"
                  type="text"
                  error={errors.name?.message}
                  {...register('name')}
                />

                {/* Locked Slug Field */}
                <div>
                  <label htmlFor="settings-venue-slug" className="block text-sm font-medium text-slate-700">
                    Slug đường dẫn
                  </label>
                  <div className="relative mt-1.5">
                    <input
                      id="settings-venue-slug"
                      type="text"
                      value={currentVenue.slug}
                      readOnly
                      disabled
                      aria-readonly="true"
                      aria-describedby="settings-venue-slug-note"
                      className="min-h-[44px] w-full cursor-not-allowed rounded-lg border border-slate-200 bg-slate-100 pr-10 pl-3.5 text-sm font-medium text-slate-600 tabular-nums"
                    />
                    <span
                      aria-hidden="true"
                      title="Slug đã khóa"
                      className="pointer-events-none absolute inset-y-0 right-3 flex items-center text-slate-400"
                    >
                      <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <rect x="4" y="11" width="16" height="10" rx="2" />
                        <path d="M8 11V7a4 4 0 018 0v4" />
                      </svg>
                    </span>
                  </div>
                  <p id="settings-venue-slug-note" className="mt-1.5 text-xs text-slate-500">
                    Link không thể đổi sau khi tạo để tránh gián đoạn đường dẫn và mã QR đã in tại sân.
                  </p>
                </div>

                <Input
                  id="settings-venue-address"
                  label="Địa chỉ *"
                  type="text"
                  error={errors.address?.message}
                  {...register('address')}
                />

                <Input
                  id="settings-venue-phone"
                  label="Số điện thoại liên hệ *"
                  type="tel"
                  inputMode="tel"
                  autoComplete="tel"
                  placeholder="0901 234 567"
                  error={errors.phone?.message}
                  {...register('phone')}
                />
              </div>
            </div>

            <hr className="border-slate-200" />

            {/* Group: Chính sách đặt & hủy sân */}
            <div>
              <h3 className="mb-4 text-base font-bold text-slate-900">Chính sách đặt &amp; hủy sân</h3>
              <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
                {/* Hủy trước */}
                <div>
                  <label htmlFor="settings-cancel-hours" className="block text-sm font-medium text-slate-700">
                    Hủy trước (giờ)
                  </label>
                  <div
                    className={`mt-1.5 flex items-center overflow-hidden rounded-lg border bg-white transition focus-within:ring-2 ${
                      errors.cancelBeforeHours
                        ? 'border-red-500 focus-within:border-red-600 focus-within:ring-red-200'
                        : 'border-slate-300 focus-within:border-turf-700 focus-within:ring-turf-100'
                    }`}
                  >
                    <input
                      id="settings-cancel-hours"
                      type="number"
                      min={0}
                      aria-invalid={errors.cancelBeforeHours ? 'true' : 'false'}
                      aria-describedby={errors.cancelBeforeHours ? 'settings-cancel-hours-error' : undefined}
                      className="min-h-[44px] w-full border-0 px-3 text-sm text-slate-900 tabular-nums focus:outline-none"
                      {...register('cancelBeforeHours', { valueAsNumber: true })}
                    />
                    <span className="flex min-h-[44px] items-center border-l border-slate-200 bg-slate-50 px-2.5 text-xs whitespace-nowrap text-slate-500">
                      giờ trước đá
                    </span>
                  </div>
                  {errors.cancelBeforeHours && (
                    <p id="settings-cancel-hours-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {errors.cancelBeforeHours.message}
                    </p>
                  )}
                </div>

                {/* Đặt trước tối thiểu */}
                <div>
                  <label htmlFor="settings-min-notice" className="block text-sm font-medium text-slate-700">
                    Đặt trước tối thiểu
                  </label>
                  <div
                    className={`mt-1.5 flex items-center overflow-hidden rounded-lg border bg-white transition focus-within:ring-2 ${
                      errors.minNoticeMin
                        ? 'border-red-500 focus-within:border-red-600 focus-within:ring-red-200'
                        : 'border-slate-300 focus-within:border-turf-700 focus-within:ring-turf-100'
                    }`}
                  >
                    <input
                      id="settings-min-notice"
                      type="number"
                      min={0}
                      aria-invalid={errors.minNoticeMin ? 'true' : 'false'}
                      aria-describedby={errors.minNoticeMin ? 'settings-min-notice-error' : undefined}
                      className="min-h-[44px] w-full border-0 px-3 text-sm text-slate-900 tabular-nums focus:outline-none"
                      {...register('minNoticeMin', { valueAsNumber: true })}
                    />
                    <span className="flex min-h-[44px] items-center border-l border-slate-200 bg-slate-50 px-3 text-xs whitespace-nowrap text-slate-500">
                      phút
                    </span>
                  </div>
                  {errors.minNoticeMin && (
                    <p id="settings-min-notice-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {errors.minNoticeMin.message}
                    </p>
                  )}
                </div>

                {/* Đặt trước tối đa */}
                <div>
                  <label htmlFor="settings-max-advance" className="block text-sm font-medium text-slate-700">
                    Đặt trước tối đa
                  </label>
                  <div
                    className={`mt-1.5 flex items-center overflow-hidden rounded-lg border bg-white transition focus-within:ring-2 ${
                      errors.maxAdvanceDays
                        ? 'border-red-500 focus-within:border-red-600 focus-within:ring-red-200'
                        : 'border-slate-300 focus-within:border-turf-700 focus-within:ring-turf-100'
                    }`}
                  >
                    <input
                      id="settings-max-advance"
                      type="number"
                      min={1}
                      max={180}
                      aria-invalid={errors.maxAdvanceDays ? 'true' : 'false'}
                      aria-describedby={errors.maxAdvanceDays ? 'settings-max-advance-error' : undefined}
                      className="min-h-[44px] w-full border-0 px-3 text-sm text-slate-900 tabular-nums focus:outline-none"
                      {...register('maxAdvanceDays', { valueAsNumber: true })}
                    />
                    <span className="flex min-h-[44px] items-center border-l border-slate-200 bg-slate-50 px-3 text-xs whitespace-nowrap text-slate-500">
                      ngày
                    </span>
                  </div>
                  {errors.maxAdvanceDays && (
                    <p id="settings-max-advance-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {errors.maxAdvanceDays.message}
                    </p>
                  )}
                </div>
              </div>

              <div className="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2">
                {/* Bước khung giờ */}
                <div>
                  <label htmlFor="settings-slot-step" className="block text-sm font-medium text-slate-700">
                    Bước khung giờ
                  </label>
                  <select
                    id="settings-slot-step"
                    aria-invalid={errors.slotStepMin ? 'true' : 'false'}
                    aria-describedby={errors.slotStepMin ? 'settings-slot-step-error' : undefined}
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
                    <p id="settings-slot-step-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {errors.slotStepMin.message}
                    </p>
                  )}
                </div>

                {/* Số lượt chờ tối đa mỗi SĐT */}
                <div>
                  <label htmlFor="settings-max-pending" className="block text-sm font-medium text-slate-700">
                    Số lượt chờ tối đa mỗi SĐT
                  </label>
                  <div
                    className={`mt-1.5 flex items-center overflow-hidden rounded-lg border bg-white transition focus-within:ring-2 ${
                      errors.maxPendingPerPhone
                        ? 'border-red-500 focus-within:border-red-600 focus-within:ring-red-200'
                        : 'border-slate-300 focus-within:border-turf-700 focus-within:ring-turf-100'
                    }`}
                  >
                    <input
                      id="settings-max-pending"
                      type="number"
                      min={1}
                      aria-invalid={errors.maxPendingPerPhone ? 'true' : 'false'}
                      aria-describedby={errors.maxPendingPerPhone ? 'settings-max-pending-error' : undefined}
                      className="min-h-[44px] w-full border-0 px-3 text-sm text-slate-900 tabular-nums focus:outline-none"
                      {...register('maxPendingPerPhone', { valueAsNumber: true })}
                    />
                    <span className="flex min-h-[44px] items-center border-l border-slate-200 bg-slate-50 px-3 text-xs whitespace-nowrap text-slate-500">
                      lượt
                    </span>
                  </div>
                  {errors.maxPendingPerPhone && (
                    <p id="settings-max-pending-error" role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                      {errors.maxPendingPerPhone.message}
                    </p>
                  )}
                </div>
              </div>
            </div>

            <div className="flex justify-end pt-2">
              <Button type="submit" loading={isSubmitting}>
                {isSubmitting ? 'Đang lưu cài đặt...' : 'Lưu cài đặt'}
              </Button>
            </div>
          </form>
        </section>

        {/* Right Column (1fr): Public Link + QR Code Box (Stitch B6) */}
        <aside
          aria-labelledby="public-link-heading"
          className="space-y-5 rounded-xl border border-slate-200 bg-white p-6 shadow-xs lg:col-span-1"
        >
          <h3 id="public-link-heading" className="text-base font-bold text-slate-900">
            Link đặt sân
          </h3>

          {/* URL Display Box */}
          <div className="rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5">
            <p className="truncate text-sm font-medium text-slate-900 tabular-nums" title={publicUrl}>
              {publicUrl}
            </p>
          </div>

          {/* Action Buttons */}
          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={handleCopyLink}
              className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-lg border border-turf-200 bg-turf-100 px-3 text-sm font-semibold text-turf-800 transition hover:bg-turf-200/70 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              {copied ? (
                <>
                  <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
                    <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                  </svg>
                  <span>Đã sao chép</span>
                </>
              ) : (
                <>
                  <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <rect x="9" y="9" width="13" height="13" rx="2" />
                    <path d="M5 15H4a2 2 0 01-2-2V4a2 2 0 012-2h9a2 2 0 012 2v1" />
                  </svg>
                  <span>Sao chép</span>
                </>
              )}
            </button>

            <Link
              to={`/v/${currentVenue.slug}`}
              className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none"
            >
              <span>Mở trang</span>
              <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path strokeLinecap="round" strokeLinejoin="round" d="M18 13v6a2 2 0 01-2 2H5a2 2 0 01-2-2V8a2 2 0 012-2h6M15 3h6v6M10 14L21 3" />
              </svg>
            </Link>
          </div>

          {/* QR Code Preview */}
          <div className="flex flex-col items-center rounded-xl border border-slate-200 bg-slate-50 p-5 text-center">
            <div
              ref={qrContainerRef}
              className="rounded-lg border border-slate-200 bg-white p-3 shadow-2xs"
            >
              <QRCodeCanvas
                value={publicUrl}
                size={180}
                level="M"
                includeMargin
                title={`Mã QR đặt sân ${currentVenue.name}`}
              />
            </div>
            <p className="mt-3 text-xs font-medium text-slate-600">
              Quét mã để đặt <span className="font-semibold text-slate-900">{currentVenue.name}</span>
            </p>
            <p className="mt-0.5 text-[11px] text-slate-500">In và dán tại quầy lễ tân hoặc khu vực sân</p>
          </div>

          {/* Download QR Button */}
          <Button type="button" variant="secondary" fullWidth onClick={handleDownloadQrPng}>
            <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path strokeLinecap="round" strokeLinejoin="round" d="M21 15v4a2 2 0 01-2 2H5a2 2 0 01-2-2v-4M7 10l5 5 5-5M12 15V3" />
            </svg>
            <span>Tải mã QR (PNG)</span>
          </Button>
        </aside>
      </div>
    </div>
  );
}
