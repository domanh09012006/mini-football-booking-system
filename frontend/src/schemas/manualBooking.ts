import { z } from 'zod';
import { isValidVietnamPhone, normalizePhone, PHONE_INVALID_MESSAGE } from '../utils/phone';

export const manualBookingSchema = z.object({
  pitchId: z.coerce.number().int().positive('Vui lòng chọn sân'),
  date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Vui lòng chọn ngày hợp lệ'),
  startTime: z.string().regex(/^\d{2}:\d{2}$/, 'Vui lòng chọn giờ bắt đầu'),
  durationMin: z.coerce
    .number()
    .int()
    .min(15, 'Thời lượng tối thiểu 15 phút')
    .max(240, 'Thời lượng tối đa 240 phút'),
  customerName: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập tên khách')
    .min(2, 'Tên khách hàng phải từ 2 đến 100 ký tự')
    .max(100, 'Tên khách hàng tối đa 100 ký tự'),
  phone: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập số điện thoại')
    .refine((val) => isValidVietnamPhone(val), {
      message: PHONE_INVALID_MESSAGE,
    })
    .transform((val) => normalizePhone(val)),
  teamName: z.string().trim().max(80, 'Tên đội tối đa 80 ký tự'),
});

export type ManualBookingFormValues = z.input<typeof manualBookingSchema>;
export type ManualBookingSubmitValues = z.output<typeof manualBookingSchema>;
