// ovo se koristi za lijepe status oznake u tabelama

export function Status({ value }) {
    if (!value) {
        return <span className="status status-muted">N/A</span>;
    }

    const normalized = String(value).toLowerCase().replaceAll('_', '-');

    return (
        <span className={`status status-${normalized}`}>
      {String(value).replaceAll('_', ' ')}
    </span>
    );
}