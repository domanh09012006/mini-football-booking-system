import { useEffect, useRef, useState } from 'react';
import { parseApiError } from '../api/client';
import { EmptyState } from '../components/EmptyState';
import { ErrorBanner } from '../components/ErrorBanner';
import { LoadingSpinner } from '../components/LoadingSpinner';
import { Button } from '../components/ui/Button';
import { ConfirmModal } from '../components/ui/ConfirmModal';
import { Input } from '../components/ui/Input';
import { useToast } from '../components/ui/Toast';
import { useCurrentVenue } from '../hooks/useCurrentVenue';
import { useCreatePitch, useOwnerPitches, useUpdatePitch } from '../hooks/useOwnerData';
import type { OwnerPitchResponse, PitchType } from '../types/api';
import { formatPitchType } from '../utils/format';

const PITCH_TYPES: { value: PitchType; label: string }[] = [
  { value: 'FIVE', label: 'Sân 5' },
  { value: 'SEVEN', label: 'Sân 7' },
  { value: 'ELEVEN', label: 'Sân 11' },
];

interface PendingDeactivation {
  pitch: OwnerPitchResponse;
  nextName: string;
  nextType: PitchType;
  source: 'toggle' | 'form';
}

export function OwnerPitchesPage() {
  const { currentVenue } = useCurrentVenue();
  const { showToast } = useToast();

  const pitchesQuery = useOwnerPitches(currentVenue?.id);
  const createPitchMutation = useCreatePitch(currentVenue?.id, currentVenue?.slug);
  const updatePitchMutation = useUpdatePitch(currentVenue?.id, currentVenue?.slug);

  const nameInputRef = useRef<HTMLInputElement | null>(null);
  const formPanelRef = useRef<HTMLElement | null>(null);

  const [mode, setMode] = useState<'create' | 'edit'>('create');
  const [editingPitch, setEditingPitch] = useState<OwnerPitchResponse | null>(null);
  const [name, setName] = useState('');
  const [type, setType] = useState<PitchType>('FIVE');
  const [active, setActive] = useState(true);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formBannerError, setFormBannerError] = useState<string | null>(null);
  const [togglingPitchId, setTogglingPitchId] = useState<number | null>(null);
  const [pendingDeactivation, setPendingDeactivation] = useState<PendingDeactivation | null>(null);

  // Reset form when switching venue
  useEffect(() => {
    setMode('create');
    setEditingPitch(null);
    setName('');
    setType('FIVE');
    setActive(true);
    setFieldErrors({});
    setFormBannerError(null);
    setPendingDeactivation(null);
  }, [currentVenue?.id]);

  if (!currentVenue) {
    return null;
  }

  const pitches = pitchesQuery.data ?? [];

  const openCreateMode = () => {
    setMode('create');
    setEditingPitch(null);
    setName('');
    setType('FIVE');
    setActive(true);
    setFieldErrors({});
    setFormBannerError(null);
    formPanelRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    window.setTimeout(() => nameInputRef.current?.focus(), 120);
  };

  const openEditMode = (pitch: OwnerPitchResponse) => {
    setMode('edit');
    setEditingPitch(pitch);
    setName(pitch.name);
    setType(pitch.type);
    setActive(pitch.active);
    setFieldErrors({});
    setFormBannerError(null);
    formPanelRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    window.setTimeout(() => nameInputRef.current?.focus(), 120);
  };

  const executeUpdate = async (
    pitch: OwnerPitchResponse,
    payload: { name: string; type: PitchType; active: boolean },
    source: 'toggle' | 'form',
  ) => {
    if (source === 'toggle') {
      setTogglingPitchId(pitch.id);
    }
    setFormBannerError(null);
    setFieldErrors({});

    try {
      const updated = await updatePitchMutation.mutateAsync({
        pitchId: pitch.id,
        payload,
      });

      if (source === 'toggle') {
        showToast(
          updated.active
            ? `Đã bật hoạt động ${updated.name}`
            : `Đã tạm ngưng ${updated.name}`,
          'success',
        );
        if (editingPitch?.id === updated.id) {
          setEditingPitch(updated);
          setActive(updated.active);
        }
      } else {
        showToast(`Đã lưu thông tin ${updated.name}`, 'success');
        setEditingPitch(updated);
        setName(updated.name);
        setType(updated.type);
        setActive(updated.active);
      }
    } catch (error) {
      const parsed = parseApiError(error);
      if (source === 'toggle') {
        showToast(parsed.message, 'error');
      } else if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      } else {
        setFormBannerError(parsed.message);
      }
    } finally {
      if (source === 'toggle') {
        setTogglingPitchId(null);
      }
    }
  };

  const handleToggleRow = (pitch: OwnerPitchResponse) => {
    const nextActive = !pitch.active;
    if (!nextActive && pitch.upcomingBookings > 0) {
      setPendingDeactivation({
        pitch,
        nextName: pitch.name,
        nextType: pitch.type,
        source: 'toggle',
      });
      return;
    }
    void executeUpdate(
      pitch,
      { name: pitch.name, type: pitch.type, active: nextActive },
      'toggle',
    );
  };

  const handleSubmitForm = async (event: React.FormEvent) => {
    event.preventDefault();
    setFormBannerError(null);
    setFieldErrors({});

    const trimmedName = name.trim();
    const clientErrors: Record<string, string> = {};
    if (!trimmedName) {
      clientErrors.name = 'Tên sân không được để trống';
    } else if (trimmedName.length > 80) {
      clientErrors.name = 'Tên sân tối đa 80 ký tự';
    }

    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    if (mode === 'create') {
      try {
        const created = await createPitchMutation.mutateAsync({
          name: trimmedName,
          type,
        });
        showToast(`Đã thêm ${created.name}`, 'success');
        setName('');
        setType('FIVE');
        nameInputRef.current?.focus();
      } catch (error) {
        const parsed = parseApiError(error);
        if (parsed.status === 400 && Object.keys(parsed.fieldErrors).length > 0) {
          setFieldErrors(parsed.fieldErrors);
        } else {
          setFormBannerError(parsed.message);
        }
      }
      return;
    }

    if (!editingPitch) return;

    // Confirm before deactivating a pitch that has upcoming confirmed bookings
    if (editingPitch.active && !active && editingPitch.upcomingBookings > 0) {
      setPendingDeactivation({
        pitch: editingPitch,
        nextName: trimmedName,
        nextType: type,
        source: 'form',
      });
      return;
    }

    await executeUpdate(
      editingPitch,
      { name: trimmedName, type, active },
      'form',
    );
  };

  const handleConfirmDeactivate = async () => {
    if (!pendingDeactivation) return;
    const target = pendingDeactivation;
    setPendingDeactivation(null);
    await executeUpdate(
      target.pitch,
      { name: target.nextName, type: target.nextType, active: false },
      target.source,
    );
  };

  const isSavingForm = createPitchMutation.isPending || updatePitchMutation.isPending;

  return (
    <div className="space-y-6">
      {/* Stitch B7 Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="text-2xl font-bold tracking-tight text-slate-900">Quản lý sân bóng</h2>
          <span className="inline-flex items-center rounded-full bg-slate-200/80 px-3 py-1 text-xs font-semibold text-slate-700 tabular-nums">
            {pitches.length} sân
          </span>
        </div>
        <Button type="button" onClick={openCreateMode}>
          <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4">
            <path strokeLinecap="round" d="M12 5v14M5 12h14" />
          </svg>
          <span>Thêm sân</span>
        </Button>
      </div>

      {pitchesQuery.isLoading ? (
        <LoadingSpinner label="Đang tải danh sách sân..." />
      ) : pitchesQuery.isError ? (
        <ErrorBanner
          title="Không thể tải danh sách sân"
          message={parseApiError(pitchesQuery.error).message}
          onRetry={() => void pitchesQuery.refetch()}
        />
      ) : (
        <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
          {/* Left Column (7/12): Pitch Table (Desktop) / Cards (Mobile) */}
          <div className="lg:col-span-7">
            {pitches.length === 0 ? (
              <EmptyState
                title="Chưa có sân bóng nào"
                description="Hãy thêm sân đầu tiên ở biểu mẫu bên cạnh để bắt đầu thiết lập bảng giá và nhận đặt sân."
              />
            ) : (
              <>
                {/* Desktop Table */}
                <div className="hidden overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xs md:block">
                  <div className="overflow-x-auto">
                    <table className="w-full border-collapse text-left text-sm">
                      <thead>
                        <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600">
                          <th className="px-5 py-3.5">Tên sân</th>
                          <th className="px-4 py-3.5">Loại sân</th>
                          <th className="px-4 py-3.5">Lượt đặt sắp tới</th>
                          <th className="px-4 py-3.5">Trạng thái</th>
                          <th className="px-5 py-3.5 text-right">Thao tác</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {pitches.map((pitch) => {
                          const isSelected = mode === 'edit' && editingPitch?.id === pitch.id;
                          const isToggling = togglingPitchId === pitch.id;
                          return (
                            <tr
                              key={pitch.id}
                              className={`transition ${
                                isSelected ? 'bg-turf-50/70' : 'hover:bg-slate-50/70'
                              }`}
                            >
                              <td
                                className={`px-5 py-4 font-semibold ${
                                  isSelected ? 'text-turf-800' : 'text-slate-900'
                                }`}
                              >
                                {pitch.name}
                              </td>
                              <td className="px-4 py-4">
                                <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-700">
                                  {formatPitchType(pitch.type)}
                                </span>
                              </td>
                              <td className="px-4 py-4 tabular-nums">
                                {pitch.upcomingBookings > 0 ? (
                                  <span className="inline-flex items-center rounded-full bg-peak-100 px-2.5 py-0.5 text-xs font-semibold text-peak-800">
                                    {pitch.upcomingBookings} lượt
                                  </span>
                                ) : (
                                  <span className="text-xs text-slate-500">0 lượt</span>
                                )}
                              </td>
                              <td className="px-4 py-4">
                                <div className="flex items-center gap-2.5">
                                  <button
                                    type="button"
                                    role="switch"
                                    aria-checked={pitch.active}
                                    aria-label={`Chuyển trạng thái hoạt động cho ${pitch.name}`}
                                    disabled={isToggling}
                                    onClick={() => handleToggleRow(pitch)}
                                    className={`relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:ring-offset-2 focus-visible:outline-none disabled:opacity-50 ${
                                      pitch.active ? 'bg-turf-700' : 'bg-slate-300'
                                    }`}
                                  >
                                    <span
                                      className={`pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow transition ${
                                        pitch.active ? 'translate-x-5' : 'translate-x-0'
                                      }`}
                                    />
                                  </button>
                                  <span
                                    className={`text-xs font-medium ${
                                      pitch.active ? 'text-turf-700' : 'text-slate-500'
                                    }`}
                                  >
                                    {pitch.active ? 'Đang hoạt động' : 'Tạm ngưng'}
                                  </span>
                                </div>
                              </td>
                              <td className="px-5 py-4 text-right">
                                <button
                                  type="button"
                                  onClick={() => openEditMode(pitch)}
                                  className={`inline-flex min-h-[36px] items-center justify-center rounded-lg px-3.5 text-xs font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                                    isSelected
                                      ? 'bg-turf-100 text-turf-800'
                                      : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
                                  }`}
                                >
                                  Sửa
                                </button>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                </div>

                {/* Mobile Cards (< md) */}
                <div className="space-y-3 md:hidden">
                  {pitches.map((pitch) => {
                    const isSelected = mode === 'edit' && editingPitch?.id === pitch.id;
                    const isToggling = togglingPitchId === pitch.id;
                    return (
                      <div
                        key={pitch.id}
                        className={`rounded-xl border bg-white p-4 shadow-xs ${
                          isSelected ? 'border-turf-600 bg-turf-50/40' : 'border-slate-200'
                        }`}
                      >
                        <div className="flex items-start justify-between gap-3">
                          <div>
                            <h3 className="text-base font-bold text-slate-900">{pitch.name}</h3>
                            <div className="mt-1.5 flex flex-wrap items-center gap-2">
                              <span className="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                                {formatPitchType(pitch.type)}
                              </span>
                              <span
                                className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold tabular-nums ${
                                  pitch.upcomingBookings > 0
                                    ? 'bg-peak-100 text-peak-800'
                                    : 'bg-slate-100 text-slate-500'
                                }`}
                              >
                                {pitch.upcomingBookings} lượt sắp tới
                              </span>
                            </div>
                          </div>

                          <button
                            type="button"
                            onClick={() => openEditMode(pitch)}
                            className="inline-flex min-h-[44px] items-center rounded-lg border border-slate-300 bg-white px-4 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                          >
                            Sửa
                          </button>
                        </div>

                        <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3">
                          <span
                            className={`text-xs font-semibold ${
                              pitch.active ? 'text-turf-700' : 'text-slate-500'
                            }`}
                          >
                            {pitch.active ? 'Đang hoạt động' : 'Tạm ngưng nhận lịch'}
                          </span>
                          <button
                            type="button"
                            role="switch"
                            aria-checked={pitch.active}
                            aria-label={`Chuyển trạng thái hoạt động cho ${pitch.name}`}
                            disabled={isToggling}
                            onClick={() => handleToggleRow(pitch)}
                            className={`relative inline-flex h-7 w-12 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none disabled:opacity-50 ${
                              pitch.active ? 'bg-turf-700' : 'bg-slate-300'
                            }`}
                          >
                            <span
                              className={`pointer-events-none inline-block h-6 w-6 transform rounded-full bg-white shadow transition ${
                                pitch.active ? 'translate-x-5' : 'translate-x-0'
                              }`}
                            />
                          </button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </>
            )}
          </div>

          {/* Right Column (5/12): Add / Edit Pitch Panel (Stitch B7) */}
          <section
            ref={formPanelRef}
            aria-labelledby="pitch-form-heading"
            className="rounded-xl border border-turf-200 bg-white p-6 shadow-xs lg:col-span-5"
          >
            <div className="mb-5 flex items-center justify-between gap-2">
              <h3 id="pitch-form-heading" className="text-lg font-bold text-slate-900">
                {mode === 'create' ? 'Thêm sân mới' : `Chỉnh sửa: ${editingPitch?.name ?? ''}`}
              </h3>
              {mode === 'edit' && (
                <button
                  type="button"
                  onClick={openCreateMode}
                  className="text-xs font-semibold text-turf-700 hover:underline"
                >
                  + Chuyển sang thêm mới
                </button>
              )}
            </div>

            {formBannerError && (
              <div
                role="alert"
                className="mb-4 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm font-medium text-red-700"
              >
                {formBannerError}
              </div>
            )}

            <form onSubmit={handleSubmitForm} noValidate className="space-y-5">
              <Input
                ref={nameInputRef}
                id="pitch-name-input"
                label="Tên sân *"
                type="text"
                maxLength={80}
                placeholder="Ví dụ: Sân 5A, Sân 7B..."
                value={name}
                onChange={(e) => {
                  setName(e.target.value);
                  setFieldErrors((prev) => ({ ...prev, name: '' }));
                }}
                error={fieldErrors.name || undefined}
              />

              {/* Pitch Type Chips */}
              <div>
                <span className="block text-sm font-medium text-slate-700">
                  Loại sân <span className="text-red-600">*</span>
                </span>
                <div
                  role="radiogroup"
                  aria-label="Chọn loại sân"
                  className="mt-2 grid grid-cols-3 gap-2.5"
                >
                  {PITCH_TYPES.map((option) => {
                    const selected = type === option.value;
                    return (
                      <button
                        key={option.value}
                        type="button"
                        role="radio"
                        aria-checked={selected}
                        onClick={() => {
                          setType(option.value);
                          setFieldErrors((prev) => ({ ...prev, type: '' }));
                          setFormBannerError(null);
                        }}
                        className={`min-h-[44px] rounded-lg border text-sm font-semibold transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                          selected
                            ? 'border-turf-700 bg-turf-700 text-white'
                            : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                        }`}
                      >
                        {option.label}
                      </button>
                    );
                  })}
                </div>
                {fieldErrors.type && (
                  <p role="alert" className="mt-1.5 text-xs font-medium text-red-600">
                    {fieldErrors.type}
                  </p>
                )}
                {mode === 'edit' && (editingPitch?.upcomingBookings ?? 0) > 0 && (
                  <p className="mt-1.5 text-xs text-slate-500">
                    Sân đang có {editingPitch?.upcomingBookings} lượt đặt sắp tới — hệ thống không cho phép đổi loại sân cho tới khi các lượt này hoàn tất.
                  </p>
                )}
              </div>

              {mode === 'edit' && (
                <div className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50/70 px-3.5 py-3">
                  <div>
                    <p className="text-sm font-medium text-slate-900">Bật nhận lịch đặt trực tuyến</p>
                    <p className="text-xs text-slate-500">
                      Tắt sân sẽ ẩn khỏi trang khách nhưng không hủy các lượt đã đặt.
                    </p>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={active}
                    aria-label="Bật nhận lịch đặt trực tuyến"
                    onClick={() => setActive((prev) => !prev)}
                    className={`relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
                      active ? 'bg-turf-700' : 'bg-slate-300'
                    }`}
                  >
                    <span
                      className={`pointer-events-none inline-block h-5 w-5 transform rounded-full bg-white shadow transition ${
                        active ? 'translate-x-5' : 'translate-x-0'
                      }`}
                    />
                  </button>
                </div>
              )}

              <div className="flex items-center justify-end gap-2.5 border-t border-slate-100 pt-4">
                {mode === 'edit' && (
                  <Button type="button" variant="secondary" onClick={openCreateMode}>
                    Hủy
                  </Button>
                )}
                <Button type="submit" loading={isSavingForm}>
                  {mode === 'create'
                    ? isSavingForm
                      ? 'Đang thêm...'
                      : 'Thêm sân'
                    : isSavingForm
                      ? 'Đang lưu...'
                      : 'Lưu sân'}
                </Button>
              </div>
            </form>
          </section>
        </div>
      )}

      {/* Confirmation modal when deactivating a pitch with upcoming confirmed bookings */}
      <ConfirmModal
        open={Boolean(pendingDeactivation)}
        title={`Tạm ngưng ${pendingDeactivation?.pitch.name ?? ''}?`}
        description={
          <p>
            Sân này đang còn{' '}
            <strong className="text-slate-900">
              {pendingDeactivation?.pitch.upcomingBookings} lượt đặt sắp tới
            </strong>
            . Các lượt đặt này <strong>không bị hủy</strong>; khách mới sẽ không thấy sân này trên trang đặt sân cho đến khi bạn bật lại.
          </p>
        }
        confirmLabel="Vẫn tạm ngưng sân"
        cancelLabel="Giữ hoạt động"
        danger
        loading={updatePitchMutation.isPending}
        onConfirm={() => void handleConfirmDeactivate()}
        onClose={() => setPendingDeactivation(null)}
      />
    </div>
  );
}
