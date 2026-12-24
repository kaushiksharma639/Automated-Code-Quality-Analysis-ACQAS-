import { useMemo, useState } from 'react';
import { Search, Trash2, GitCompare, PlusCircle, Clock } from 'lucide-react';

function formatTime(iso) {
  if (!iso) return '';
  const date = new Date(iso);
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export default function Sidebar({
  history,
  activeId,
  compareMode,
  baselineId,
  onToggleCompareMode,
  onSelectAnalysis,
  onSelectBaseline,
  onDeleteAnalysis,
  onNewAnalysis,
}) {
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return history;
    return history.filter(
      (item) =>
        item.title?.toLowerCase().includes(q) ||
        item.detectedLanguage?.toLowerCase().includes(q) ||
        item.status?.toLowerCase().includes(q)
    );
  }, [history, query]);

  return (
    <aside className="sidebar">
      <div className="sidebar-header">
        <div className="sidebar-title-row">
          <h2>Saved History ({history.length})</h2>
          <div style={{ display: 'flex', gap: 6 }}>
            <button
              type="button"
              className={`btn ${compareMode ? 'btn-primary' : 'btn-secondary'}`}
              style={{ padding: '5px 9px', fontSize: 12 }}
              onClick={onToggleCompareMode}
              disabled={history.length < 2}
              title="Compare two saved runs"
            >
              <GitCompare size={13} />
              Compare
            </button>
            <button
              type="button"
              className="btn btn-secondary"
              style={{ padding: '5px 9px', fontSize: 12 }}
              onClick={onNewAnalysis}
              title="Start a new analysis"
            >
              <PlusCircle size={13} />
              New
            </button>
          </div>
        </div>

        <div className="search-box">
          <Search size={14} />
          <input
            type="text"
            placeholder="Filter by file, language, status..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
      </div>

      {compareMode && (
        <div className="compare-bar">
          <strong>Compare Mode Active</strong>
          <span>
            {baselineId
              ? 'Now click a second run below to compare against your baseline.'
              : 'Step 1: Click the older baseline run below.'}
          </span>
        </div>
      )}

      <div className="history-list">
        {filtered.length === 0 ? (
          <div className="empty-state" style={{ padding: '24px 10px' }}>
            {history.length === 0
              ? 'No scans yet. Paste code or upload a file to run your first check.'
              : 'No saved scans match your filter.'}
          </div>
        ) : (
          filtered.map((item) => {
            const isSelected = item.id === activeId;
            const isBaseline = item.id === baselineId;
            return (
              <div
                key={item.id}
                className={`history-item ${isSelected ? 'active' : ''} ${isBaseline ? 'baseline' : ''}`}
                onClick={() =>
                  compareMode ? onSelectBaseline(item.id) : onSelectAnalysis(item.id)
                }
              >
                <div className="history-row">
                  <span className="history-title" title={item.title}>
                    {isBaseline ? '[Baseline] ' : ''}
                    {item.title}
                  </span>
                  <span className={`score-pill ${item.status}`}>
                    {item.score}
                  </span>
                </div>
                <div className="history-meta">
                  <span>
                    {item.detectedLanguage} • {item.totalIssues} issue{item.totalIssues === 1 ? '' : 's'}
                  </span>
                  <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                    <Clock size={11} />
                    {formatTime(item.createdAt)}
                    {!compareMode && (
                      <button
                        type="button"
                        className="btn btn-ghost"
                        style={{ padding: 2, marginLeft: 2 }}
                        title="Delete analysis"
                        onClick={(e) => {
                          e.stopPropagation();
                          onDeleteAnalysis(item.id);
                        }}
                      >
                        <Trash2 size={12} />
                      </button>
                    )}
                  </span>
                </div>
              </div>
            );
          })
        )}
      </div>
    </aside>
  );
}
