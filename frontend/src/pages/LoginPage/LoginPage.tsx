import { useState, FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { LogIn, AlertCircle, Loader2 } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import { Header } from '../../components/Header/Header';
import { getHomeRoute } from '../../utils/roleHome';
import { focusFieldById } from '../../utils/formFocus';
import './LoginPage.css';

interface LoginFieldErrors {
    phoneNumber?: string;
    password?: string;
}

export function LoginPage() {
    const [phoneNumber, setPhoneNumber] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState<string | null>(null);
    const [fieldErrors, setFieldErrors] = useState<LoginFieldErrors>({});
    const [isLoading, setIsLoading] = useState(false);

    const { login } = useAuth();
    const navigate = useNavigate();

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setError(null);

        const nextErrors: LoginFieldErrors = {};
        if (!phoneNumber.trim()) {
            nextErrors.phoneNumber = 'Please enter your phone number';
        }
        if (!password.trim()) {
            nextErrors.password = 'Please enter your password';
        }

        if (nextErrors.phoneNumber || nextErrors.password) {
            setFieldErrors(nextErrors);
            focusFieldById(nextErrors.phoneNumber ? 'phoneNumber' : 'password');
            return;
        }

        setFieldErrors({});
        setIsLoading(true);
        try {
            const result = await login(phoneNumber, password);
            if (result.success) {
                navigate(getHomeRoute(result.role!));
            } else {
                setError(result.error || 'Login failed');
            }
        } catch {
            setError('An unexpected error occurred');
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <div className="login-page">
            <Header />
            <main className="login-container">
                <div className="login-card">
                    <div className="login-header">
                        <div className="login-icon">
                            <LogIn size={32} />
                        </div>
                        <h1>Welcome Back</h1>
                        <p>Sign in to manage your tournaments</p>
                    </div>

                    <form onSubmit={handleSubmit} className="login-form" noValidate>
                        {error && (
                            <div className="error-message" role="alert">
                                <AlertCircle size={16} />
                                <span>{error}</span>
                            </div>
                        )}

                        <div className="form-group">
                            <label htmlFor="phoneNumber">
                                <span>
                                    Phone Number<span className="required-mark" aria-hidden="true">*</span>
                                </span>
                            </label>
                            <input
                                type="tel"
                                id="phoneNumber"
                                value={phoneNumber}
                                onChange={(e) => {
                                    setPhoneNumber(e.target.value);
                                    if (fieldErrors.phoneNumber) {
                                        setFieldErrors((prev) => ({ ...prev, phoneNumber: undefined }));
                                    }
                                }}
                                placeholder="Enter your phone number"
                                autoComplete="tel"
                                className={fieldErrors.phoneNumber ? 'input-error' : undefined}
                                aria-invalid={Boolean(fieldErrors.phoneNumber)}
                                aria-describedby={fieldErrors.phoneNumber ? 'login-phone-error' : undefined}
                                disabled={isLoading}
                            />
                            {fieldErrors.phoneNumber && (
                                <p id="login-phone-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.phoneNumber}</span>
                                </p>
                            )}
                        </div>

                        <div className="form-group">
                            <label htmlFor="password">
                                <span>
                                    Password<span className="required-mark" aria-hidden="true">*</span>
                                </span>
                            </label>
                            <input
                                type="password"
                                id="password"
                                value={password}
                                onChange={(e) => {
                                    setPassword(e.target.value);
                                    if (fieldErrors.password) {
                                        setFieldErrors((prev) => ({ ...prev, password: undefined }));
                                    }
                                }}
                                placeholder="Enter your password"
                                autoComplete="current-password"
                                className={fieldErrors.password ? 'input-error' : undefined}
                                aria-invalid={Boolean(fieldErrors.password)}
                                aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
                                disabled={isLoading}
                            />
                            {fieldErrors.password && (
                                <p id="login-password-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.password}</span>
                                </p>
                            )}
                        </div>

                        <button
                            type="submit"
                            className="login-button"
                            disabled={isLoading}
                        >
                            {isLoading ? (
                                <>
                                    <Loader2 size={18} className="spinner" />
                                    Signing In...
                                </>
                            ) : (
                                <>
                                    <LogIn size={18} />
                                    Sign In
                                </>
                            )}
                        </button>
                    </form>

                    <div className="login-footer">
                        <p>
                            Don't have an account?{' '}
                            <Link to="/signup">Create one</Link>
                        </p>
                    </div>
                </div>
            </main>
        </div>
    );
}
