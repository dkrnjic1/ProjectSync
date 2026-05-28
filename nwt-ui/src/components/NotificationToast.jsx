// NotificationToast.jsx
//
// Renders a stack of notification popups in the bottom-right corner.
// Each toast auto-dismisses after 5 seconds.
// The user can also dismiss manually via the × button.
//
// Props:
//   toasts        — array of { id, type, message } from useNotifications
//   onDismiss     — (id: string) => void

import { useEffect, useRef } from 'react';

// Map backend NotificationType enum values to readable labels and accent colours
const TYPE_META = {
    TASK_ASSIGNMENT: { label: 'Task Assigned',     color: '#2563eb', bg: '#eff6ff' },
    COMMENT:         { label: 'New Comment',        color: '#0891b2', bg: '#ecfeff' },
    PROJECT_ACTIVITY:{ label: 'Project Activity',   color: '#7c3aed', bg: '#f5f3ff' },
};

function getTypeMeta(type) {
    return TYPE_META[type] ?? { label: 'Notification', color: '#475569', bg: '#f8fafc' };
}

// ── Single Toast ──────────────────────────────────────────────────────────────
function Toast({ toast, onDismiss }) {
    const timerRef = useRef(null);
    const meta     = getTypeMeta(toast.type);

    useEffect(() => {
        timerRef.current = setTimeout(() => onDismiss(toast.id), 5000);
        return () => clearTimeout(timerRef.current);
    }, [toast.id, onDismiss]);

    return (
        <div
            role="alert"
            aria-live="polite"
            style={{
                display:         'flex',
                flexDirection:   'column',
                gap:             '6px',
                background:      meta.bg,
                border:          `1px solid ${meta.color}30`,
                borderLeft:      `4px solid ${meta.color}`,
                borderRadius:    '14px',
                padding:         '14px 16px',
                boxShadow:       '0 8px 30px rgba(15,23,42,0.12)',
                width:           '320px',
                position:        'relative',
                animation:       'toastSlideIn 0.25s ease-out',
                flexShrink:      0,
            }}
        >
            {/* Type badge + dismiss button row */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span
                    style={{
                        fontSize:     '11px',
                        fontWeight:   800,
                        color:        meta.color,
                        letterSpacing:'0.06em',
                        textTransform:'uppercase',
                        background:   `${meta.color}18`,
                        padding:      '3px 8px',
                        borderRadius: '999px',
                    }}
                >
                    {meta.label}
                </span>

                <button
                    onClick={() => onDismiss(toast.id)}
                    aria-label="Dismiss notification"
                    style={{
                        background:   'transparent',
                        border:       'none',
                        cursor:       'pointer',
                        color:        '#94a3b8',
                        fontSize:     '16px',
                        lineHeight:   1,
                        padding:      '0 2px',
                        fontWeight:   700,
                    }}
                >
                    ×
                </button>
            </div>

            {/* Message */}
            <p
                style={{
                    margin:     0,
                    fontSize:   '13px',
                    color:      '#1e293b',
                    lineHeight: 1.45,
                    wordBreak:  'break-word',
                }}
            >
                {toast.message}
            </p>

            {/* Progress bar that depletes over 5 s */}
            <div
                style={{
                    position:     'absolute',
                    bottom:       0,
                    left:         0,
                    height:       '3px',
                    width:        '100%',
                    borderRadius: '0 0 14px 14px',
                    background:   `${meta.color}30`,
                    overflow:     'hidden',
                }}
            >
                <div
                    style={{
                        height:           '100%',
                        background:       meta.color,
                        animation:        'toastProgress 5s linear forwards',
                        transformOrigin:  'left',
                    }}
                />
            </div>
        </div>
    );
}

// ── Toast Container ───────────────────────────────────────────────────────────
export function NotificationToast({ toasts, onDismiss }) {
    if (!toasts || toasts.length === 0) return null;

    return (
        <>
            {/* Keyframe animations injected once into the document */}
            <style>{`
                @keyframes toastSlideIn {
                    from { transform: translateX(120%); opacity: 0; }
                    to   { transform: translateX(0);    opacity: 1; }
                }
                @keyframes toastProgress {
                    from { transform: scaleX(1); }
                    to   { transform: scaleX(0); }
                }
            `}</style>

            <div
                aria-label="Notification toasts"
                style={{
                    position:       'fixed',
                    bottom:         '24px',
                    right:          '24px',
                    zIndex:         9999,
                    display:        'flex',
                    flexDirection:  'column-reverse',  // newest at bottom
                    gap:            '10px',
                    pointerEvents:  'none',             // don't block clicks behind
                }}
            >
                {toasts.map(toast => (
                    <div key={toast.id} style={{ pointerEvents: 'auto' }}>
                        <Toast toast={toast} onDismiss={onDismiss} />
                    </div>
                ))}
            </div>
        </>
    );
}