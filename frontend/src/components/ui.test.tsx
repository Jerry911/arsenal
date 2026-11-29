import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { clean, Field, Modal, numOrNull } from './ui'
import { I18nProvider } from '../i18n'

describe('Field', () => {
  it('links the label and the hint to the input', () => {
    render(<Field id="email" label="E-mailadres" hint="Uw adres"><input /></Field>)
    const input = screen.getByLabelText('E-mailadres')
    expect(input).toHaveAttribute('id', 'email')
    expect(input).toHaveAccessibleDescription('Uw adres')
  })
  it('shows an error instead of the hint', () => {
    render(<Field label="Naam" hint="hint" error="Verplicht"><input /></Field>)
    expect(screen.getByLabelText('Naam')).toHaveAccessibleDescription('Verplicht')
  })
})

describe('Modal', () => {
  it('closes with Escape and the close button', () => {
    const onClose = vi.fn()
    render(<I18nProvider><Modal id="m" title="Titel" onClose={onClose}>inhoud</Modal></I18nProvider>)
    expect(screen.getByRole('dialog', { name: 'Titel' })).toBeInTheDocument()
    fireEvent.keyDown(window, { key: 'Escape' })
    fireEvent.click(document.getElementById('modal-close')!)
    expect(onClose).toHaveBeenCalledTimes(2)
  })
})

describe('helpers', () => {
  it('clean turns empty strings into null', () => {
    expect(clean({ a: '', b: 'x', c: 0 })).toEqual({ a: null, b: 'x', c: 0 })
  })
  it('numOrNull', () => {
    expect(numOrNull('')).toBeNull()
    expect(numOrNull('12')).toBe(12)
    expect(numOrNull('abc')).toBeNull()
  })
})
