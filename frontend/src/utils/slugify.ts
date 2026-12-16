export const SLUG_MIN_LENGTH = 3;
export const SLUG_MAX_LENGTH = 60;
export const SLUG_REGEX = /^[a-z0-9]+(-[a-z0-9]+)*$/;

/**
 * Must stay synchronized with backend VenueSlugs.RESERVED_SLUGS.
 */
export const RESERVED_SLUGS = new Set<string>([
  'admin',
  'api',
  'login',
  'register',
  'logout',
  'owner',
  'v',
  'app',
  'www',
  'static',
  'assets',
  'docs',
  'swagger-ui',
  'v3',
  'health',
  'actuator',
  'public',
  'auth',
  'dashboard',
  'settings',
  'help',
  'support',
]);

/**
 * Converts a Vietnamese venue name into a URL-safe lowercase slug.
 * Strips diacritics (including đ -> d), replaces non-alphanumeric runs with '-', and trims hyphens.
 */
export function slugify(input: string): string {
  return input
    .replace(/[đĐ]/g, 'd')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, SLUG_MAX_LENGTH)
    .replace(/-+$/g, '');
}

export function normalizeSlug(raw: string): string {
  return raw.trim().toLowerCase();
}

export function isReservedSlug(raw: string): boolean {
  return RESERVED_SLUGS.has(normalizeSlug(raw));
}

export function isValidSlugFormat(raw: string): boolean {
  const normalized = normalizeSlug(raw);
  return (
    normalized.length >= SLUG_MIN_LENGTH &&
    normalized.length <= SLUG_MAX_LENGTH &&
    SLUG_REGEX.test(normalized)
  );
}
