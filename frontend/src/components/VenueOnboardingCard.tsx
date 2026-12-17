import { Link } from 'react-router-dom';
import {
  useOwnerOpeningHours,
  useOwnerPitches,
  useOwnerPriceRules,
} from '../hooks/useOwnerData';

interface VenueOnboardingCardProps {
  venueId: number;
  venueName: string;
  compact?: boolean;
}

/**
 * Stitch B10 3-step onboarding card guiding owners through:
 * Step 1: Thêm sân (/owner/pitches)
 * Step 2: Giờ mở cửa (/owner/opening-hours)
 * Step 3: Bảng giá (/owner/pricing)
 */
export function VenueOnboardingCard({
  venueId,
  venueName,
  compact = false,
}: VenueOnboardingCardProps) {
  const pitchesQuery = useOwnerPitches(venueId);
  const hoursQuery = useOwnerOpeningHours(venueId);
  const rulesQuery = useOwnerPriceRules(venueId);

  const hasPitches = (pitchesQuery.data?.length ?? 0) > 0;
  const hasOpeningHours = (hoursQuery.data ?? []).some((d) => !d.closed);
  const hasPriceRules = (rulesQuery.data?.length ?? 0) > 0;

  // Hide compact banner once all 3 steps are done
  if (compact && hasPitches && hasOpeningHours && hasPriceRules) {
    return null;
  }

  const nextStep = !hasPitches ? 1 : !hasOpeningHours ? 2 : !hasPriceRules ? 3 : 0;

  const steps = [
    {
      num: 1,
      title: 'Thêm sân bóng đầu tiên',
      description: 'Khai báo tên sân (ví dụ Sân 5A) và chọn loại Sân 5, Sân 7 hoặc Sân 11.',
      to: '/owner/pitches',
      cta: hasPitches ? 'Quản lý sân' : '+ Thêm sân ngay',
      done: hasPitches,
    },
    {
      num: 2,
      title: 'Thiết lập giờ mở cửa',
      description: 'Cấu hình khung giờ hoạt động 7 ngày trong tuần (ví dụ 06:00 – 24:00).',
      to: '/owner/opening-hours',
      cta: hasOpeningHours ? 'Chỉnh giờ mở cửa' : 'Cài đặt giờ mở cửa',
      done: hasOpeningHours,
    },
    {
      num: 3,
      title: 'Cấu hình bảng giá',
      description: 'Đặt đơn giá theo loại sân, ngày trong tuần và giờ thường / giờ cao điểm.',
      to: '/owner/pricing',
      cta: hasPriceRules ? 'Chỉnh bảng giá' : 'Thiết lập bảng giá',
      done: hasPriceRules,
    },
  ];

  return (
    <section
      aria-labelledby="venue-onboarding-title"
      className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8"
    >
      <div className={compact ? 'mb-5' : 'mx-auto mb-8 max-w-xl text-center'}>
        {!compact && (
          <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-turf-100 text-turf-700">
            <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
              <rect x="3" y="5" width="18" height="14" rx="2" />
              <path d="M12 5v14M3 9h3v6H3M21 9h-3v6h3" />
              <circle cx="12" cy="12" r="2.2" />
            </svg>
          </div>
        )}
        <h3
          id="venue-onboarding-title"
          className={
            compact
              ? 'text-lg font-bold text-slate-900'
              : 'text-xl font-bold tracking-tight text-slate-900 sm:text-2xl'
          }
        >
          {compact
            ? `Hoàn tất thiết lập ${venueName} trong 3 bước`
            : 'Chào mừng bạn! Thiết lập cụm sân trong 3 bước'}
        </h3>
        <p className="mt-1.5 text-sm leading-relaxed text-slate-600">
          {compact
            ? 'Hoàn thành 3 bước bên dưới để cụm sân sẵn sàng nhận lịch đặt trực tuyến từ khách hàng.'
            : `${venueName} chưa có sân nào để nhận đặt lịch. Hoàn thành 3 bước dưới đây để mở đặt sân trực tuyến.`}
        </p>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
        {steps.map((step) => {
          const isCurrent = step.num === nextStep;
          return (
            <div
              key={step.num}
              className={`flex flex-col justify-between rounded-xl p-5 transition ${
                isCurrent
                  ? 'border-2 border-turf-700 bg-turf-50/70'
                  : step.done
                    ? 'border border-turf-200 bg-turf-50/30'
                    : 'border border-slate-200 bg-white'
              }`}
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span
                    className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-bold ${
                      isCurrent
                        ? 'bg-turf-700 text-white'
                        : step.done
                          ? 'bg-turf-100 text-turf-800'
                          : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    Bước {step.num}
                  </span>
                  {step.done ? (
                    <span className="inline-flex items-center gap-1 text-xs font-semibold text-turf-700">
                      <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
                        <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                      </svg>
                      Đã thiết lập
                    </span>
                  ) : isCurrent ? (
                    <span className="text-xs font-bold text-turf-700">Cần làm ngay</span>
                  ) : null}
                </div>
                <h4 className="mt-3 text-base font-bold text-slate-900">{step.title}</h4>
                <p className="mt-1.5 text-sm leading-relaxed text-slate-600">{step.description}</p>
              </div>

              <Link
                to={step.to}
                className={`mt-5 inline-flex min-h-[44px] w-full items-center justify-center rounded-lg px-4 text-sm font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                  isCurrent
                    ? 'bg-turf-700 text-white hover:bg-turf-800'
                    : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                {step.cta}
              </Link>
            </div>
          );
        })}
      </div>
    </section>
  );
}
