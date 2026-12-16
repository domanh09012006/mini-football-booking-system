import { z } from 'zod';
import { isValidVietnamPhone, normalizePhone, PHONE_INVALID_MESSAGE } from '../utils/phone';
import { isReservedSlug, isValidSlugFormat, normalizeSlug } from '../utils/slugify';

export const ALLOWED_SLOT_STEPS = [15, 30, 60] as const;

export const DEFAULT_VENUE_POLICIES = {
  slotStepMin: 30,
  minNoticeMin: 60,
  maxAdvanceDays: 30,
  cancelBeforeHours: 24,
  maxPendingPerPhone: 3,
} as const;

const venueBaseFields = {
  name: z
    .string()
    .trim()
    .min(1, 'Tên cụm sân không được để trống')
    .min(2, 'Tên cụm sân phải từ 2 đến 120 ký tự')
    .max(120, 'Tên cụm sân phải từ 2 đến 120 ký tự'),
  address: z
    .string()
    .trim()
    .min(1, 'Địa chỉ không được để trống')
    .max(255, 'Địa chỉ tối đa 255 ký tự'),
  phone: z
    .string()
    .trim()
    .min(1, 'Số điện thoại không được để trống')
    .refine((val) => isValidVietnamPhone(val), {
      message: PHONE_INVALID_MESSAGE,
    })
    .transform((val) => normalizePhone(val)),
  slotStepMin: z
    .number({ error: 'Vui lòng chọn bước khung giờ' })
    .refine((val: number): boolean => val === 15 || val === 30 || val === 60, {
      message: 'Bước khung giờ chỉ chấp nhận 15, 30 hoặc 60 phút',
    }),
  minNoticeMin: z
    .number({ error: 'Vui lòng nhập số phút hợp lệ' })
    .int('Phải là số nguyên')
    .min(0, 'Thời gian đặt trước tối thiểu phải lớn hơn hoặc bằng 0 phút'),
  maxAdvanceDays: z
    .number({ error: 'Vui lòng nhập số ngày hợp lệ' })
    .int('Phải là số nguyên')
    .min(1, 'Số ngày đặt trước tối đa phải từ 1 đến 180 ngày')
    .max(180, 'Số ngày đặt trước tối đa phải từ 1 đến 180 ngày'),
  cancelBeforeHours: z
    .number({ error: 'Vui lòng nhập số giờ hợp lệ' })
    .int('Phải là số nguyên')
    .min(0, 'Thời gian cho phép hủy trước phải lớn hơn hoặc bằng 0 giờ'),
  maxPendingPerPhone: z
    .number({ error: 'Vui lòng nhập số lượt hợp lệ' })
    .int('Phải là số nguyên')
    .min(1, 'Số lượt đặt chờ tối đa mỗi SĐT phải lớn hơn hoặc bằng 1'),
};

export const createVenueSchema = z.object({
  ...venueBaseFields,
  slug: z
    .string()
    .trim()
    .min(1, 'Slug không được để trống')
    .transform((val) => normalizeSlug(val))
    .refine((val) => !isReservedSlug(val), {
      message: 'Slug này được hệ thống dành riêng, vui lòng chọn slug khác',
    })
    .refine((val) => isValidSlugFormat(val), {
      message: 'Slug chỉ gồm chữ thường, số và dấu gạch ngang (từ 3 đến 60 ký tự)',
    }),
});

export type CreateVenueFormValues = z.infer<typeof createVenueSchema>;

export const updateVenueSchema = z.object({
  ...venueBaseFields,
});

export type UpdateVenueFormValues = z.infer<typeof updateVenueSchema>;
