import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { MecaDatePicker } from '../MecaDatePicker';
import { MecaDateTimePicker } from '../MecaDateTimePicker';
import { MecaSelect } from '../MecaSelect';

describe('MecaSelect', () => {
  const options = [
    { value: 'OP1', label: 'Opción Uno' },
    { value: 'OP2', label: 'Opción Dos' },
    { value: 'OP3', label: 'Opción Tres', disabled: true },
  ];

  it('abre con teclado, navega opciones omitiendo deshabilitadas, selecciona con Enter y cierra con Escape', () => {
    const onChange = vi.fn();
    render(
      <MecaSelect
        id="demo-select"
        ariaLabel="Selector demo"
        testId="demo-select"
        value="OP1"
        onChange={onChange}
        options={options}
      />,
    );

    const combobox = screen.getByRole('combobox', { name: 'Selector demo' });
    fireEvent.keyDown(combobox, { key: 'ArrowDown' });

    const listbox = screen.getByRole('listbox');
    expect(listbox).toBeInTheDocument();

    // ArrowDown salta OP2 y luego OP3 (disabled) vuelve a OP1
    fireEvent.keyDown(combobox, { key: 'ArrowDown' });
    fireEvent.keyDown(combobox, { key: 'Enter' });
    expect(onChange).toHaveBeenCalledWith('OP2');

    // Escape cierra sin disparar onChange
    fireEvent.keyDown(combobox, { key: 'ArrowDown' });
    expect(screen.getByRole('listbox')).toBeInTheDocument();
    fireEvent.keyDown(combobox, { key: 'Escape' });
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
  });

  it('permite búsqueda en listas extensas y conserva proxy nativo para testId', () => {
    const onChange = vi.fn();
    const manyOptions = Array.from({ length: 10 }, (_, idx) => ({
      value: `VAL-${idx + 1}`,
      label: `Elemento ${idx + 1}`,
    }));
    render(
      <MecaSelect
        ariaLabel="Lista larga"
        testId="long-select"
        value="VAL-1"
        onChange={onChange}
        options={manyOptions}
      />,
    );

    const combobox = screen.getByRole('combobox', { name: 'Lista larga' });
    fireEvent.click(combobox);

    const searchInput = screen.getByLabelText('Filtrar opciones');
    fireEvent.change(searchInput, { target: { value: 'Elemento 9' } });
    expect(screen.getAllByRole('option')).toHaveLength(1);

    fireEvent.mouseDown(screen.getByRole('option', { name: 'Elemento 9' }));
    expect(onChange).toHaveBeenCalledWith('VAL-9');

    // Proxy nativo
    fireEvent.change(screen.getByTestId('long-select'), {
      target: { value: 'VAL-4' },
    });
    expect(onChange).toHaveBeenCalledWith('VAL-4');
  });

  it('oculta la búsqueda cuando searchable={false} incluso con más de 8 opciones', () => {
    const onChange = vi.fn();
    const tenOptions = Array.from({ length: 10 }, (_, idx) => ({
      value: `CAT-${idx + 1}`,
      label: `Categoría ${idx + 1}`,
    }));
    render(
      <MecaSelect
        ariaLabel="Categoría"
        testId="category-select"
        value="CAT-1"
        onChange={onChange}
        searchable={false}
        options={tenOptions}
      />,
    );

    const combobox = screen.getByRole('combobox', { name: 'Categoría' });
    fireEvent.click(combobox);

    expect(screen.queryByLabelText('Filtrar opciones')).not.toBeInTheDocument();
    expect(screen.getAllByRole('option')).toHaveLength(10);

    fireEvent.keyDown(combobox, { key: 'ArrowDown' });
    fireEvent.keyDown(combobox, { key: 'Enter' });
    expect(onChange).toHaveBeenCalledWith('CAT-2');
  });
});

describe('MecaDatePicker', () => {
  it('abre calendario, cambia de mes, respeta min/max y conserva formato YYYY-MM-DD local', () => {
    const onChange = vi.fn();
    render(
      <MecaDatePicker
        id="demo-date"
        ariaLabel="Fecha objetivo"
        testId="demo-date"
        value="2026-12-10"
        min="2026-12-05"
        max="2027-01-15"
        onChange={onChange}
      />,
    );

    const trigger = screen.getByRole('button', { name: 'Fecha objetivo' });
    expect(trigger).toHaveTextContent('10/12/2026');

    fireEvent.click(trigger);
    expect(
      screen.getByRole('dialog', { name: 'Selector de fecha' }),
    ).toBeInTheDocument();
    expect(screen.getByText('diciembre 2026')).toBeInTheDocument();

    // Día fuera de rango (04/12/2026 < min) deshabilitado
    expect(screen.getByRole('button', { name: '04/12/2026' })).toBeDisabled();

    // Cambiar al mes siguiente (enero 2027) y seleccionar 12/01/2027
    fireEvent.click(screen.getByRole('button', { name: 'Mes siguiente' }));
    expect(screen.getByText('enero 2027')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '12/01/2027' }));
    expect(onChange).toHaveBeenCalledWith('2027-01-12');
  });

  it('permite limpiar fecha opcional y cerrar con Escape', () => {
    const onChange = vi.fn();
    render(
      <MecaDatePicker
        ariaLabel="Fecha opcional"
        testId="opt-date"
        value="2026-12-10"
        onChange={onChange}
      />,
    );

    const trigger = screen.getByRole('button', { name: 'Fecha opcional' });
    fireEvent.click(trigger);
    expect(
      screen.getByRole('dialog', { name: 'Selector de fecha' }),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Limpiar' }));
    expect(onChange).toHaveBeenCalledWith('');
    expect(
      screen.queryByRole('dialog', { name: 'Selector de fecha' }),
    ).not.toBeInTheDocument();

    fireEvent.click(trigger);
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(
      screen.queryByRole('dialog', { name: 'Selector de fecha' }),
    ).not.toBeInTheDocument();
  });
});

describe('MecaDateTimePicker', () => {
  it('abre calendario, cambia de mes, selecciona día preservando la hora y ajusta hora/minutos con límites', () => {
    const onChange = vi.fn();
    render(
      <MecaDateTimePicker
        id="dt-demo"
        ariaLabel="Fecha y hora del evento"
        testId="dt-demo"
        value="2026-12-05T00:59"
        required
        onChange={onChange}
      />,
    );

    const trigger = screen.getByRole('button', {
      name: 'Fecha y hora del evento',
    });
    expect(trigger).toHaveTextContent('05/12/2026, 00:59');

    fireEvent.click(trigger);
    expect(
      screen.getByRole('dialog', { name: 'Selector de fecha y hora' }),
    ).toBeInTheDocument();

    // Cambiar de mes y seleccionar día preservando 00:59
    fireEvent.click(screen.getByRole('button', { name: 'Mes siguiente' }));
    expect(screen.getByText('enero 2027')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: '2027-01-12' }));
    expect(onChange).toHaveBeenLastCalledWith('2027-01-12T00:59');

    // Límite inferior hora: 00 -> ArrowDown -> 23
    const hourSpin = screen.getByRole('spinbutton', { name: 'Hora' });
    fireEvent.keyDown(hourSpin, { key: 'ArrowDown' });
    expect(onChange).toHaveBeenLastCalledWith('2026-12-05T23:59');

    // Límite superior minutos: 59 -> ArrowUp -> 00
    const minSpin = screen.getByRole('spinbutton', { name: 'Minutos' });
    fireEvent.keyDown(minSpin, { key: 'ArrowUp' });
    expect(onChange).toHaveBeenLastCalledWith('2026-12-05T00:00');
  });

  it('maneja valor vacío, permite Escape sin propagar al contenedor y conserva proxy nativo', () => {
    const onChange = vi.fn();
    const onParentKeyDown = vi.fn();
    render(
      <div onKeyDown={onParentKeyDown}>
        <MecaDateTimePicker
          ariaLabel="Fecha y hora vacía"
          testId="dt-empty"
          value=""
          onChange={onChange}
        />
      </div>,
    );

    const trigger = screen.getByRole('button', { name: 'Fecha y hora vacía' });
    expect(trigger).toHaveTextContent('dd/mm/aaaa, --:--');

    fireEvent.click(trigger);
    const dialog = screen.getByRole('dialog', {
      name: 'Selector de fecha y hora',
    });
    fireEvent.keyDown(dialog, { key: 'Escape' });

    expect(
      screen.queryByRole('dialog', { name: 'Selector de fecha y hora' }),
    ).not.toBeInTheDocument();
    expect(onParentKeyDown).not.toHaveBeenCalled();

    fireEvent.change(screen.getByTestId('dt-empty'), {
      target: { value: '2026-12-05T14:30' },
    });
    expect(onChange).toHaveBeenCalledWith('2026-12-05T14:30');
  });
});
