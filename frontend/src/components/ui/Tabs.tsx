interface TabItem<T extends string> {
  value: T;
  label: string;
}

interface TabsProps<T extends string> {
  items: TabItem<T>[];
  value: T;
  onChange: (value: T) => void;
  ariaLabel?: string;
}

export function Tabs<T extends string>({
  items,
  value,
  onChange,
  ariaLabel = 'Chuyển đổi chế độ',
}: TabsProps<T>) {
  return (
    <div
      role="tablist"
      aria-label={ariaLabel}
      className="grid grid-cols-2 rounded-lg border border-slate-200 bg-slate-100 p-1"
    >
      {items.map((item) => {
        const isActive = item.value === value;
        return (
          <button
            key={item.value}
            type="button"
            role="tab"
            aria-selected={isActive}
            onClick={() => onChange(item.value)}
            className={`min-h-[44px] rounded-md px-3 py-2 text-sm transition focus-visible:ring-2 focus-visible:ring-turf-600 focus-visible:outline-none ${
              isActive
                ? 'bg-white font-semibold text-turf-700 shadow-xs'
                : 'font-medium text-slate-600 hover:text-slate-900'
            }`}
          >
            {item.label}
          </button>
        );
      })}
    </div>
  );
}
