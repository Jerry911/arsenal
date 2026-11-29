import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { USER, byId, mockApi, renderWithApp } from '../test/utils'
import AdminTemplates from './AdminTemplates'

const ADMIN = { ...USER, role: 'ADMIN' }
const summary = (province: string, extra = {}) => ({
  province, fieldCount: 0, mappedCount: 0, bundled: false, customised: false, bundledAvailable: false, ...extra,
})
const detail = {
  province: 'WEST_VLAANDEREN', formType: 'MODEL4', fileName: 'model4-west-vlaanderen.pdf', authorityAddress: null,
  fields: [
    { name: 'Naam', type: 'text', options: [] },
    { name: 'Type#pistool', type: 'radio-option', options: ['pistool'] },
    { name: 'Gedaan te', type: 'text', options: [] },
  ],
  mapping: { Naam: 'applicant.lastName', 'Type#pistool': 'weapon1.is.PISTOL', 'Gedaan te': 'a|=Gent' },
  keys: [{ key: 'applicant.lastName', description: 'Naam / Nom' }, { key: 'weapon1.is.PISTOL', description: 'Vakje: pistool' }],
  weaponsPerForm: 1, weaponPages: '1', bundled: true, customised: false, bundledAvailable: true,
  bundledTitle: 'Aanvraagformulier West-Vlaanderen', bundledVersion: '2026-11',
}

describe('AdminTemplates', () => {
  it('shows the included official forms and keeps mapping expressions when saving', async () => {
    const calls = mockApi({
      'GET /api/auth/me': ADMIN,
      'GET /api/admin/templates': [
        summary('WEST_VLAANDEREN', { fileName: 'model4-west-vlaanderen.pdf', fieldCount: 61, mappedCount: 50, bundled: true, bundledAvailable: true }),
        summary('BRUSSELS'),
      ],
      'GET /api/admin/templates/WEST_VLAANDEREN': detail,
      'PUT /api/admin/templates/WEST_VLAANDEREN': (body: unknown) => ({ ...detail, ...(body as object), customised: true }),
    })
    renderWithApp(<AdminTemplates />, '/admin/templates')
    expect(await screen.findByText('Officieel formulier meegeleverd')).toBeInTheDocument()

    fireEvent.click(screen.getByText('West-Vlaanderen'))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText(/levert het officiële formulier van deze provincie mee/)).toBeInTheDocument()
    // radio options are listed one by one; expressions stay as typed
    expect(within(dialog).getByText('pistool')).toBeInTheDocument()
    expect(within(dialog).getByLabelText('Gedaan te')).toHaveValue('a|=Gent')
    // not customised: nothing to reset
    expect(document.getElementById('tpl-reset')).toBeNull()

    fireEvent.change(within(dialog).getByLabelText('Naam'), { target: { value: 'applicant.fullName' } })
    fireEvent.change(byId('tpl-pages'), { target: { value: '1-2' } })
    fireEvent.click(byId('tpl-save'))
    await waitFor(() => expect(calls.some((c) => c.method === 'PUT')).toBe(true))
    expect(calls.find((c) => c.method === 'PUT')?.body).toEqual({
      mapping: { Naam: 'applicant.fullName', 'Type#pistool': 'weapon1.is.PISTOL', 'Gedaan te': 'a|=Gent' },
      authorityAddress: '', weaponsPerForm: 1, weaponPages: '1-2',
    })
    // now customised: it can be reset to the included form
    expect(await within(dialog).findByText('Terugzetten naar meegeleverd formulier')).toBeInTheDocument()
  })

  it('resets a customised form to the included one after confirmation', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const calls = mockApi({
      'GET /api/auth/me': ADMIN,
      'GET /api/admin/templates': [summary('WEST_VLAANDEREN', { fileName: 'eigen.pdf', customised: true, bundledAvailable: true })],
      'GET /api/admin/templates/WEST_VLAANDEREN': { ...detail, fileName: 'eigen.pdf', bundled: false, customised: true },
      'POST /api/admin/templates/WEST_VLAANDEREN/reset': detail,
    })
    renderWithApp(<AdminTemplates />, '/admin/templates')
    fireEvent.click(await screen.findByText('West-Vlaanderen'))
    await screen.findByText(/levert Arsenal een officieel formulier met kant-en-klare koppeling mee/)
    fireEvent.click(byId('tpl-reset'))
    await waitFor(() => expect(calls.some((c) => c.path.endsWith('/reset?form=MODEL4'))).toBe(true))
    expect(await screen.findByText(/levert het officiële formulier van deze provincie mee/)).toBeInTheDocument()
  })
})
