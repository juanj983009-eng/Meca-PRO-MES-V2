import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { LoginForm } from './LoginForm';
import * as useAuthModule from '../context/useAuth';

describe('LoginForm Component', () => {
  it('handles submission and clears password field immediately', async () => {
    const loginMock = vi.fn().mockResolvedValue(undefined);

    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: false,
      user: null,
      roles: [],
      permissions: [],
      scopes: [],
      activeScope: null,
      error: null,
      login: loginMock,
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: vi.fn(),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(<LoginForm />);

    const usernameInput = screen.getByLabelText(/Usuario/i) as HTMLInputElement;
    const passwordInput = screen.getByLabelText(
      /Contraseña/i,
    ) as HTMLInputElement;
    const submitButton = screen.getByTestId('login-submit');

    fireEvent.change(usernameInput, { target: { value: 'admin.demo' } });
    fireEvent.change(passwordInput, {
      target: { value: 'SecretPassword123!' },
    });

    expect(passwordInput.value).toBe('SecretPassword123!');

    fireEvent.click(submitButton);

    // Password input should be wiped out immediately
    expect(passwordInput.value).toBe('');

    await waitFor(() => {
      expect(loginMock).toHaveBeenCalledWith({
        username: 'admin.demo',
        password: 'SecretPassword123!',
      });
    });
  });

  it('renders error alert when auth error exists in context', () => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: false,
      user: null,
      roles: [],
      permissions: [],
      scopes: [],
      activeScope: null,
      error: 'Credenciales inválidas',
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: vi.fn(),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });

    render(<LoginForm />);

    const errorAlert = screen.getByTestId('login-error');
    expect(errorAlert).toBeInTheDocument();
    expect(errorAlert).toHaveTextContent('Credenciales inválidas');
  });
});
