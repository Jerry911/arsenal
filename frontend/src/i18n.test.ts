import { describe, expect, it } from 'vitest'
import { dictionaries } from './i18n'

const placeholders = (s: string) => (s.match(/\{\w+\}/g) ?? []).sort()

describe('translations', () => {
  const nl = dictionaries.nl as Record<string, string>
  for (const lang of ['fr', 'en'] as const) {
    const other = dictionaries[lang] as Record<string, string>
    it(`${lang} has every Dutch key, with the same placeholders`, () => {
      expect(Object.keys(other).sort()).toEqual(Object.keys(nl).sort())
      for (const key of Object.keys(nl)) {
        expect(placeholders(other[key]), key).toEqual(placeholders(nl[key]))
      }
    })
  }
  it('has no empty texts', () => {
    for (const lang of ['nl', 'fr', 'en'] as const) {
      for (const [key, value] of Object.entries(dictionaries[lang])) expect(String(value).trim(), `${lang}.${key}`).not.toBe('')
    }
  })
  it('has a translation for every backend error code that the UI shows', () => {
    for (const code of ['bad_credentials', 'locked', 'email_taken', 'national_number_invalid', 'setup_key_invalid', 'last_admin',
      'file_type', 'too_many_photos', 'recipient_not_allowed', 'noticeboard_off', 'category_invalid']) {
      expect(nl['err.' + code], code).toBeTruthy()
    }
  })
})
