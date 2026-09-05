import './CharacterCounter.css';

interface CharacterCounterProps {
    current: number;
    max: number;
}

export function CharacterCounter({ current, max }: CharacterCounterProps) {
    const isOver = current > max;
    const isNear = !isOver && current / max >= 0.9;
    const className = isOver
        ? 'char-counter char-counter--error'
        : isNear
            ? 'char-counter char-counter--warning'
            : 'char-counter';

    return <span className={className}>{current} / {max}</span>;
}
