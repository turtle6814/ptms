/**
 * Smoothly scrolls the first invalid form field (or section) into the center
 * of the viewport and focuses it (or the first focusable input inside it).
 */
export function focusFieldById(elementId: string): void {
    requestAnimationFrame(() => {
        const el = document.getElementById(elementId);
        if (!el) return;

        el.scrollIntoView({ behavior: 'smooth', block: 'center' });

        if (
            el instanceof HTMLInputElement
            || el instanceof HTMLSelectElement
            || el instanceof HTMLTextAreaElement
            || el instanceof HTMLButtonElement
        ) {
            el.focus({ preventScroll: true });
            return;
        }

        const focusable = el.querySelector<HTMLElement>(
            'input:not(:disabled), select:not(:disabled), textarea:not(:disabled), button:not(:disabled)'
        );
        focusable?.focus({ preventScroll: true });
    });
}
