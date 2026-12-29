import { z } from 'zod';
import { isValidVietnamPhone, normalizePhone, PHONE_INVALID_MESSAGE } from '../utils/phone';

export const publicBookingSchema = z.object({
  customerName: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập họ và tên')
    .min(2, 'Họ và tên phải từ 2 đến 100 ký tự')
    .max(100, 'Họ và tên tối đa 100 ký tự'),
  phone: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập số điện thoại')
    .refine((val) => isValidVietnamPhone(val), {
      message: PHONE_INVALID_MESSAGE,
    })
    .transform((val) => normalizePhone(val)),
  teamName: z
    .string()
    .trim()
    .max(80, 'Tên đội tối đa 80 ký tự'),
});

export type PublicBookingFormValues = z.input<typeof publicBookingSchema>;
export type PublicBookingSubmitValues = z.output<typeof publicBookingSchema>;
