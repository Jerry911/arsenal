import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { byId, mockApi, renderWithApp } from '../test/utils'
import Weapons from './Weapons'

const glock = { id: 3, category: 'PISTOL', actionType: 'SEMI_AUTOMATIC', make: 'Glock', model: '17', calibre: '9x19', serialNumber: 'G1', status: 'OWNED', legalBasis: 'MODEL4', photoId: 9 }
const sold = { id: 4, category: 'RIFLE', make: 'Tikka', status: 'DISPOSED' }

describe('Weapons page', () => {
  it('lists weapons with photo and hides transferred ones by default', async () => {
    mockApi({ 'GET /api/weapons': [glock, sold] })
    renderWithApp(<Weapons />)
    await waitFor(() => expect(byId('weapon-row-3')).toBeInTheDocument())
    expect(byId('weapon-row-3').querySelector('img')).toHaveAttribute('src', '/api/attachments/9')
    expect(within(byId('weapon-row-3')).getByText('Pistool')).toBeInTheDocument()
    expect(byId('weapon-row-4')).toBeNull()
    fireEvent.click(screen.getByLabelText('Ook overgedragen wapens tonen'))
    expect(byId('weapon-row-4')).toBeInTheDocument()
  })

  it('adds a weapon and then allows photos', async () => {
    const calls = mockApi({
      'GET /api/weapons': [],
      'POST /api/weapons': (body: unknown) => ({ ...(body as object), id: 10 }),
      'GET /api/weapons/10/attachments': [],
    })
    renderWithApp(<Weapons />)
    fireEvent.click(await waitFor(() => byId('weapon-add')))
    fireEvent.click(byId('weapon-tab-files'))
    expect(screen.getByText(/Sla het wapen eerst op/)).toBeInTheDocument()
    fireEvent.click(byId('weapon-tab-details'))
    expect(byId('weapon-save')).toBeDisabled()
    fireEvent.change(byId('weapon-make'), { target: { value: 'CZ' } })
    fireEvent.change(byId('weapon-model'), { target: { value: 'Shadow 2' } })
    fireEvent.change(byId('weapon-calibre'), { target: { value: '9x19' } })
    fireEvent.click(byId('weapon-save'))
    await waitFor(() => expect(calls.some((c) => c.method === 'POST' && c.path === '/api/weapons')).toBe(true))
    const sent = calls.find((c) => c.method === 'POST' && c.path === '/api/weapons')!.body as Record<string, unknown>
    expect(sent).toMatchObject({ make: 'CZ', model: 'Shadow 2', calibre: '9x19', category: 'PISTOL', status: 'OWNED' })
    fireEvent.click(byId('weapon-tab-files'))
    await waitFor(() => expect(byId('files-photo-input')).toBeInTheDocument())
  })

  it('import shows a preview and imports the rows', async () => {
    const calls = mockApi({
      'GET /api/weapons': [],
      'POST /api/weapons/import/preview': { headers: ['Merk'], recognised: { Merk: 'make' }, warnings: [], weapons: [glock, { ...glock, make: 'CZ' }] },
      'POST /api/weapons/import': { imported: 2 },
    })
    renderWithApp(<Weapons />)
    fireEvent.click(await waitFor(() => byId('weapon-import')))
    const file = new File(['Merk\nGlock\n'], 'wapens.csv', { type: 'text/csv' })
    fireEvent.change(byId('import-file'), { target: { files: [file] } })
    await waitFor(() => expect(byId('import-count')).toHaveTextContent('2 wapens gevonden'))
    fireEvent.click(byId('import-confirm'))
    await waitFor(() => expect(byId('import-done')).toHaveTextContent('2 wapens geïmporteerd'))
    expect((calls.find((c) => c.path === '/api/weapons/import')!.body as unknown[]).length).toBe(2)
  })
})
