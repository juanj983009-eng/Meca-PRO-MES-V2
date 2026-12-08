import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { StartDowntimeModal } from './StartDowntimeModal';
import type { DowntimeReason } from '../execution.types';

const mockReasons: DowntimeReason[] = [
  {
    id: 'reason-1',
    code: 'MOT-01',
    name: 'Falta de material',
    category: 'LOGISTICA',
    planned: false,
  },
  {
    id: 'reason-2',
    code: 'MOT-02',
    name: 'Mantenimiento preventivo',
    category: 'TECNICA',
    planned: true,
  },
];

describe('StartDowntimeModal', () => {
  it('no se renderiza si isOpen es false', () => {
    render(
      <StartDowntimeModal
        isOpen={false}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    expect(
      screen.queryByTestId('start-downtime-modal'),
    ).not.toBeInTheDocument();
  });

  it('renderiza título, combobox de motivos y contador de caracteres', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    expect(screen.getByTestId('start-downtime-modal')).toBeInTheDocument();
    expect(
      screen.getByText('Registrar Parada de Producción'),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('combobox', { name: /Motivo de Parada/ }),
    ).toBeInTheDocument();
    expect(screen.getByTestId('downtime-note-counter')).toHaveTextContent(
      '0 / 500',
    );

    // Confirm button is disabled initially
    expect(screen.getByTestId('confirm-downtime-button')).toBeDisabled();
  });

  it('actualiza el contador de caracteres al escribir en observaciones', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const noteInput = screen.getByTestId('downtime-note-input');
    fireEvent.change(noteInput, {
      target: { value: 'Esperando herramientas' },
    });

    expect(screen.getByTestId('downtime-note-counter')).toHaveTextContent(
      '22 / 500',
    );
  });

  it('selecciona un motivo agrupado con teclado y ejecuta onConfirm', () => {
    const onConfirmMock = vi.fn();
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={onConfirmMock}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const combobox = screen.getByRole('combobox', {
      name: /Motivo de Parada/,
    });
    fireEvent.keyDown(combobox, { key: 'ArrowDown' });
    expect(screen.getByRole('listbox')).toBeInTheDocument();
    expect(screen.getByText('LOGISTICA')).toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: /MOT-01.*Falta de material/ }),
    ).toBeInTheDocument();
    expect(screen.getByText('No planificada')).toBeInTheDocument();

    fireEvent.keyDown(combobox, { key: 'Enter' });

    const noteInput = screen.getByTestId('downtime-note-input');
    fireEvent.change(noteInput, {
      target: { value: 'Esperando lote de material' },
    });

    const confirmBtn = screen.getByTestId('confirm-downtime-button');
    expect(confirmBtn).not.toBeDisabled();

    fireEvent.click(confirmBtn);

    expect(onConfirmMock).toHaveBeenCalledWith(
      'reason-1',
      'Esperando lote de material',
    );
  });

  it('muestra mensaje de error cuando errorMessage está presente', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage="El motivo seleccionado no está disponible."
      />,
    );

    expect(screen.getByTestId('start-downtime-error-alert')).toHaveTextContent(
      'El motivo seleccionado no está disponible.',
    );
  });

  it('cierra el menú con Escape antes de cerrar el modal', () => {
    const onCloseMock = vi.fn();
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={onCloseMock}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const combobox = screen.getByRole('combobox', {
      name: /Motivo de Parada/,
    });
    fireEvent.keyDown(combobox, { key: 'ArrowDown' });
    expect(screen.getByRole('listbox')).toBeInTheDocument();

    fireEvent.keyDown(combobox, { key: 'Escape' });
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
    expect(onCloseMock).not.toHaveBeenCalled();
  });

  it('mantiene el foco en el combobox al elegir una opción', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const combobox = screen.getByRole('combobox', {
      name: /Motivo de Parada/,
    });
    fireEvent.click(combobox);
    const option = screen.getByRole('option', { name: /MOT-01/ });
    expect(option).toHaveAttribute('tabindex', '-1');

    fireEvent.click(option);
    expect(combobox).toHaveFocus();
  });

  it('cierra el modal al pulsar Cancelar o tecla Escape', () => {
    const onCloseMock = vi.fn();
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={mockReasons}
        onClose={onCloseMock}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    fireEvent.click(screen.getByTestId('cancel-downtime-button'));
    expect(onCloseMock).toHaveBeenCalledTimes(1);

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onCloseMock).toHaveBeenCalledTimes(2);
  });

  it('muestra estado de carga de motivos y deshabilita select y confirmación', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={[]}
        loadingReasons={true}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const combobox = screen.getByRole('combobox', {
      name: /Motivo de Parada/,
    });
    expect(combobox).toBeDisabled();
    expect(combobox).toHaveTextContent('Cargando motivos...');
    expect(screen.getByTestId('confirm-downtime-button')).toBeDisabled();
  });

  it('muestra mensaje de error cuando reasonsError está presente', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={[]}
        reasonsError="No se pudieron cargar los motivos de parada."
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    expect(screen.getByTestId('start-downtime-error-alert')).toHaveTextContent(
      'No se pudieron cargar los motivos de parada.',
    );
    expect(screen.getByTestId('confirm-downtime-button')).toBeDisabled();
  });

  it('deshabilita confirmación cuando reasons está vacío y no está cargando', () => {
    render(
      <StartDowntimeModal
        isOpen={true}
        reasons={[]}
        loadingReasons={false}
        onClose={vi.fn()}
        onConfirm={vi.fn()}
        isSubmitting={false}
        errorMessage={null}
      />,
    );

    const combobox = screen.getByRole('combobox', {
      name: /Motivo de Parada/,
    });
    expect(combobox).toBeDisabled();
    expect(combobox).toHaveTextContent(
      '-- No hay motivos de parada disponibles --',
    );
    expect(screen.getByTestId('confirm-downtime-button')).toBeDisabled();
  });
});
