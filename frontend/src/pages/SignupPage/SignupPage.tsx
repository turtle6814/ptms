import { useState, FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { UserPlus, AlertCircle, Loader2, CheckCircle } from 'lucide-react';
import { useAuth } from '../../context/useAuth';
import { Header } from '../../components/Header/Header';
import { focusFieldById } from '../../utils/formFocus';
import './SignupPage.css';

interface SignupFieldErrors {
    username?: string;
    phoneNumber?: string;
    password?: string;
    confirmPassword?: string;
}

export function SignupPage() {
    const [username, setUsername] = useState('');
    const [phoneNumber, setPhoneNumber] = useState('');
    const [country, setCountry] = useState('');
    const [city, setCity] = useState('');
    const [password, setPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [error, setError] = useState<string | null>(null);
    const [fieldErrors, setFieldErrors] = useState<SignupFieldErrors>({});
    const [isLoading, setIsLoading] = useState(false);

    const { signup } = useAuth();
    const navigate = useNavigate();

    const validateForm = (): SignupFieldErrors => {
        const nextErrors: SignupFieldErrors = {};
        if (!username.trim()) {
            nextErrors.username = 'Please enter a username';
        } else if (username.trim().length < 3) {
            nextErrors.username = 'Username must be at least 3 characters';
        }

        if (!phoneNumber.trim()) {
            nextErrors.phoneNumber = 'Please enter your phone number';
        } else if (!/^[0-9+\-\s()]+$/.test(phoneNumber) || phoneNumber.replace(/\D/g, '').length < 10) {
            nextErrors.phoneNumber = 'Enter a valid phone number (at least 10 digits)';
        }

        if (!password.trim()) {
            nextErrors.password = 'Please create a password';
        } else if (password.length < 6) {
            nextErrors.password = 'Password must be at least 6 characters';
        }

        if (!confirmPassword.trim()) {
            nextErrors.confirmPassword = 'Please confirm your password';
        } else if (password !== confirmPassword) {
            nextErrors.confirmPassword = 'Passwords do not match';
        }

        return nextErrors;
    };

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setError(null);

        const nextErrors = validateForm();
        const firstInvalid = nextErrors.username
            ? 'username'
            : nextErrors.phoneNumber
                ? 'phoneNumber'
                : nextErrors.password
                    ? 'password'
                    : nextErrors.confirmPassword
                        ? 'confirmPassword'
                        : null;

        if (firstInvalid) {
            setFieldErrors(nextErrors);
            focusFieldById(firstInvalid);
            return;
        }

        setFieldErrors({});
        setIsLoading(true);
        try {
            const result = await signup(username, phoneNumber, password, { country, city });
            if (result.success) {
                navigate('/');
            } else {
                setError(result.error || 'Signup failed');
            }
        } catch {
            setError('An unexpected error occurred');
        } finally {
            setIsLoading(false);
        }
    };

    const isPasswordMatch = password.length > 0 && confirmPassword.length > 0 && password === confirmPassword;

    return (
        <div className="signup-page">
            <Header />
            <main className="signup-container">
                <div className="signup-card">
                    <div className="signup-header">
                        <div className="signup-icon">
                            <UserPlus size={32} />
                        </div>
                        <h1>Create Account</h1>
                        <p>Join to manage your pickleball tournaments</p>
                    </div>

                    <form onSubmit={handleSubmit} className="signup-form" noValidate>
                        {error && (
                            <div className="error-message" role="alert">
                                <AlertCircle size={16} />
                                <span>{error}</span>
                            </div>
                        )}

                        <div className="form-group">
                            <label htmlFor="username">
                                <span>
                                    Username<span className="required-mark" aria-hidden="true">*</span>
                                </span>
                            </label>
                            <input
                                type="text"
                                id="username"
                                value={username}
                                onChange={(e) => {
                                    setUsername(e.target.value);
                                    if (fieldErrors.username) {
                                        setFieldErrors((prev) => ({ ...prev, username: undefined }));
                                    }
                                }}
                                placeholder="Choose a username"
                                autoComplete="username"
                                className={fieldErrors.username ? 'input-error' : undefined}
                                aria-invalid={Boolean(fieldErrors.username)}
                                aria-describedby={fieldErrors.username ? 'signup-username-error' : undefined}
                                disabled={isLoading}
                            />
                            {fieldErrors.username && (
                                <p id="signup-username-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.username}</span>
                                </p>
                            )}
                        </div>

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
                                aria-describedby={fieldErrors.phoneNumber ? 'signup-phone-error' : undefined}
                                disabled={isLoading}
                            />
                            {fieldErrors.phoneNumber && (
                                <p id="signup-phone-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.phoneNumber}</span>
                                </p>
                            )}
                        </div>

                        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                            <div className="form-group">
                                <label htmlFor="country">Country (optional)</label>
                                <input
                                    type="text"
                                    id="country"
                                    value={country}
                                    onChange={(e) => setCountry(e.target.value)}
                                    placeholder="e.g. Vietnam"
                                    maxLength={100}
                                    disabled={isLoading}
                                />
                            </div>
                            <div className="form-group">
                                <label htmlFor="city">City (optional)</label>
                                <input
                                    type="text"
                                    id="city"
                                    value={city}
                                    onChange={(e) => setCity(e.target.value)}
                                    placeholder="e.g. Ho Chi Minh City"
                                    maxLength={100}
                                    disabled={isLoading}
                                />
                            </div>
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
                                    if (fieldErrors.password || fieldErrors.confirmPassword) {
                                        setFieldErrors((prev) => ({
                                            ...prev,
                                            password: undefined,
                                            confirmPassword: undefined,
                                        }));
                                    }
                                }}
                                placeholder="Create a password"
                                autoComplete="new-password"
                                className={fieldErrors.password ? 'input-error' : undefined}
                                aria-invalid={Boolean(fieldErrors.password)}
                                aria-describedby={fieldErrors.password ? 'signup-password-error' : undefined}
                                disabled={isLoading}
                            />
                            {fieldErrors.password && (
                                <p id="signup-password-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.password}</span>
                                </p>
                            )}
                        </div>

                        <div className="form-group">
                            <label htmlFor="confirmPassword">
                                <span>
                                    Confirm Password<span className="required-mark" aria-hidden="true">*</span>
                                </span>
                                {isPasswordMatch && (
                                    <CheckCircle size={14} className="password-match-icon" />
                                )}
                            </label>
                            <input
                                type="password"
                                id="confirmPassword"
                                value={confirmPassword}
                                onChange={(e) => {
                                    setConfirmPassword(e.target.value);
                                    if (fieldErrors.confirmPassword) {
                                        setFieldErrors((prev) => ({ ...prev, confirmPassword: undefined }));
                                    }
                                }}
                                placeholder="Confirm your password"
                                autoComplete="new-password"
                                disabled={isLoading}
                                className={fieldErrors.confirmPassword ? 'input-error' : isPasswordMatch ? 'input-match' : undefined}
                                aria-invalid={Boolean(fieldErrors.confirmPassword)}
                                aria-describedby={fieldErrors.confirmPassword ? 'signup-confirm-error' : undefined}
                            />
                            {fieldErrors.confirmPassword && (
                                <p id="signup-confirm-error" className="field-error" role="alert">
                                    <AlertCircle size={14} />
                                    <span>{fieldErrors.confirmPassword}</span>
                                </p>
                            )}
                        </div>

                        <button
                            type="submit"
                            className="signup-button"
                            disabled={isLoading}
                        >
                            {isLoading ? (
                                <>
                                    <Loader2 size={18} className="spinner" />
                                    Creating Account...
                                </>
                            ) : (
                                <>
                                    <UserPlus size={18} />
                                    Create Account
                                </>
                            )}
                        </button>
                    </form>

                    <div className="signup-footer">
                        <p>
                            Already have an account?{' '}
                            <Link to="/login">Sign in</Link>
                        </p>
                    </div>
                </div>
            </main>
        </div>
    );
}
