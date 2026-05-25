export function FeedbackToast({ error, success, info }) {
    const messages = [
        error ? { type: 'error', text: error } : null,
        success ? { type: 'success', text: success } : null,
        info ? { type: 'info', text: info } : null
    ].filter(Boolean);

    if (messages.length === 0) return null;

    return (
        <div className="toast-stack" aria-live="polite" aria-atomic="true">
            {messages.map((message) => (
                <div key={`${message.type}-${message.text}`} className={`toast toast-${message.type}`}>
                    {message.text}
                </div>
            ))}
        </div>
    );
}