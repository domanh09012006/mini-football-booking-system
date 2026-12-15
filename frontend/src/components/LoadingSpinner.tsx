export function LoadingSpinner({ label = 'Đang tải dữ liệu...' }: { label?: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-12 text-slate-600" role="status">
      <div className="h-8 w-8 animate-spin rounded-full border-4 border-turf-200 border-t-turf-700" />
      <p className="text-sm font-medium">{label}</p>
    </div>
  );
}
