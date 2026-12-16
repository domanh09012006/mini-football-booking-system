interface ComingSoonPageProps {
  title: string;
  description?: string;
}

export function ComingSoonPage({
  title,
  description = 'Tính năng này đang được hoàn thiện và sẽ sớm ra mắt ở các giai đoạn tiếp theo.',
}: ComingSoonPageProps) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-xs">
      <span className="inline-flex rounded-full bg-peak-100 px-3 py-1 text-xs font-semibold text-peak-800">
        Sắp có
      </span>
      <h2 className="mt-3 text-xl font-bold text-slate-900">{title}</h2>
      <p className="mx-auto mt-2 max-w-md text-sm text-slate-600">{description}</p>
    </section>
  );
}
