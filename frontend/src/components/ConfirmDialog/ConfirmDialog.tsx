import { ReactNode, useEffect, useId, useRef } from 'react';
import { HelpCircle } from 'lucide-react';
import './ConfirmDialog.css';

interface ConfirmDialogProps {
    isOpen: boolean;
    title: string;
    message: string;
    icon?: ReactNode;
    confirmLabel?: string;
    cancelLabel?: string;
    loadingLabel?: string;
    isLoading?: boolean;
    onConfirm: () => void;
    onCancel: () => void;
}

export function ConfirmDialog({
    isOpen,
    title,
    message,
    icon,
    confirmLabel = 'Yes',
    cancelLabel = 'Cancel',
    loadingLabel = 'Creating...',
    isLoading = false,
    onConfirm,
    onCancel,
}: ConfirmDialogProps) {
    const titleId = useId();
    const messageId = useId();
    const cancelButtonRef = useRef<HTMLButtonElement>(null);

    useEffect(() => {
        if (!isOpen) return;

        const previouslyFocused = document.activeElement instanceof HTMLElement
            ? document.activeElement
            : null;

        cancelButtonRef.current?.focus();

        return () => {
            if (previouslyFocused && previouslyFocused.isConnected) {
                previouslyFocused.focus();
            }
        };
    }, [isOpen]);

    useEffect(() => {
        if (!isOpen) return;

        const handleKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Escape' && !isLoading) {
                event.preventDefault();
                event.stopPropagation();
                onCancel();
            }
        };

        document.addEventListener('keydown', handleKeyDown);
        return () => {
            document.removeEventListener('keydown', handleKeyDown);
        };
    }, [isOpen, isLoading, onCancel]);

    if (!isOpen) return null;

    const handleOverlayClick = () => {
        if (!isLoading) {
            onCancel();
        }
    };

    return (
        <div className="confirm-dialog-overlay" onClick={handleOverlayClick}>
            <div
                className="confirm-dialog-card"
                role="alertdialog"
                aria-modal="true"
                aria-labelledby={titleId}
                aria-describedby={messageId}
                onClick={(e) => e.stopPropagation()}
            >
                <div className="confirm-dialog-header">
                    <div className="confirm-dialog-icon" aria-hidden="true">
                        {icon ?? <HelpCircle size={22} />}
                    </div>
                    <div className="confirm-dialog-heading">
                        <h2 id={titleId}>{title}</h2>
                        <p id={messageId} className="confirm-dialog-message">
                            {message}
                        </p>
                    </div>
                </div>

                <div className="confirm-dialog-actions">
                    <button
                        ref={cancelButtonRef}
                        type="button"
                        className="confirm-dialog-btn-secondary"
                        onClick={onCancel}
                        disabled={isLoading}
                    >
                        {cancelLabel}
                    </button>
                    <button
                        type="button"
                        className="confirm-dialog-btn-primary"
                        onClick={onConfirm}
                        disabled={isLoading}
                    >
                        {isLoading ? loadingLabel : confirmLabel}
                    </button>
                </div>
            </div>
        </div>
    );
}
