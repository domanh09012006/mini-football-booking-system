import { z } from 'zod';
import { isValidVietnamPhone, normalizePhone, PHONE_INVALID_MESSAGE } from '../utils/phone';

const utf8Encoder = new TextEncoder();

export function utf8ByteLength(value: string): number {
  return utf8Encoder.encode(value).length;
}

const emailField = z
  .string()
  .trim()
  .min(1, 'Vui lòng nhập email')
  .max(255, 'Email tối đa 255 ký tự')
  .email('Email không đúng định dạng');

export const loginSchema = z.object({
  email: emailField,
  password: z.string().min(1, 'Vui lòng nhập mật khẩu'),
});

export type LoginFormValues = z.infer<typeof loginSchema>;

export const registerSchema = z
  .object({
    email: emailField,
    phone: z
      .string()
      .trim()
      .min(1, 'Vui lòng nhập số điện thoại')
      .refine((val) => isValidVietnamPhone(val), {
        message: PHONE_INVALID_MESSAGE,
      })
      .transform((val) => normalizePhone(val)),
    password: z
      .string()
      .min(1, 'Vui lòng nhập mật khẩu')
      .min(8, 'Mật khẩu tối thiểu 8 ký tự')
      .refine((val) => utf8ByteLength(val) <= 72, {
        message: 'Mật khẩu tối đa 72 byte (UTF-8)',
      }),
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu'),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: 'Mật khẩu nhập lại không khớp',
    path: ['confirmPassword'],
  });

export type RegisterFormValues = z.infer<typeof registerSchema>;
