export function ErrorBanner({
  title = 'Đã có lỗi xảy ra',
  message,
  onRetry,
  retryDisabled = false,
  retryLabel = 'Thử lại',
}: {
  title?: string;
  message: string;
  onRetry?: () => void;
  retryDisabled?: boolean;
  retryLabel?: string;
}) {
  return (
    <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-rose-900" role="alert">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-sm font-semibold">{title}</p>
          <p className="mt-0.5 text-sm text-rose-800">{message}</p>
        </div>
        {onRetry && (
          <button
            type="button"
            disabled={retryDisabled}
            onClick={onRetry}
            className="min-h-[40px] self-start rounded-lg bg-rose-700 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-rose-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {retryLabel}
          </button>
        )}
      </div>
    </div>
  );
}
