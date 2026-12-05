import { useEffect, useRef } from 'react';
import { Event } from '../api/types';
import { getEventById, subscribeEvent } from '../api';

const RESYNC_JITTER_MAX_MS = 1500;

export function useEventSubscription(
    selectedEvent: Event | null,
    onUpdate: (updated: Event) => void
): void {
    const eventId = selectedEvent?.id;
    const isCompleted = selectedEvent?.status === 'COMPLETED';
    const onUpdateRef = useRef(onUpdate);

    useEffect(() => {
        onUpdateRef.current = onUpdate;
    });

    useEffect(() => {
        if (!eventId || isCompleted) return;

        let cancelled = false;
        let resyncTimer: ReturnType<typeof setTimeout> | null = null;

        const clearPendingResync = () => {
            if (resyncTimer !== null) {
                clearTimeout(resyncTimer);
                resyncTimer = null;
            }
        };

        const scheduleResync = () => {
            if (cancelled || resyncTimer !== null) return;
            const delayMs = Math.floor(Math.random() * RESYNC_JITTER_MAX_MS);
            resyncTimer = setTimeout(async () => {
                resyncTimer = null;
                if (cancelled) return;
                const response = await getEventById(eventId);
                if (!cancelled && response.success) {
                    onUpdateRef.current(response.data);
                }
            }, delayMs);
        };

        const unsubscribe = subscribeEvent(
            eventId,
            (updated) => {
                clearPendingResync();
                onUpdateRef.current(updated);
            },
            scheduleResync
        );

        window.addEventListener('online', scheduleResync);

        return () => {
            cancelled = true;
            clearPendingResync();
            window.removeEventListener('online', scheduleResync);
            unsubscribe();
        };
    }, [eventId, isCompleted]);
}