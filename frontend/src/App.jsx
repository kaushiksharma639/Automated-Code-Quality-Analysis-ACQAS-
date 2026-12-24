import { useEffect, useState } from 'react';
import { ShieldCheck, Sliders, LogOut, User as UserIcon } from 'lucide-react';
import { api, getAiSettings, getStoredToken, saveAiSettings, setStoredToken } from './api';
import AuthScreen from './components/AuthScreen';
import Sidebar from './components/Sidebar';
import CodeWorkbench from './components/CodeWorkbench';
import ResultsPanel from './components/ResultsPanel';
import CompareModal from './components/CompareModal';
import AiSettingsModal from './components/AiSettingsModal';

export default function App() {
  const [user, setUser] = useState(null);
  const [checkingSession, setCheckingSession] = useState(true);
  const [history, setHistory] = useState([]);
  const [activeAnalysis, setActiveAnalysis] = useState(null);

  const [title, setTitle] = useState('');
  const [filename, setFilename] = useState('');
  const [code, setCode] = useState('');
  const [selectedIssueId, setSelectedIssueId] = useState(null);
  const [selectedLine, setSelectedLine] = useState(null);

  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState('');

  const [compareMode, setCompareMode] = useState(false);
  const [baselineId, setBaselineId] = useState(null);
  const [comparison, setComparison] = useState(null);

  const [aiSettings, setAiSettings] = useState(() => getAiSettings());
  const [showAiModal, setShowAiModal] = useState(false);
  const [resultsMinimized, setResultsMinimized] = useState(false);

  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setCheckingSession(false);
      return;
    }
    api
      .me()
      .then((u) => setUser(u))
      .catch(() => setStoredToken(''))
      .finally(() => setCheckingSession(false));
  }, []);

  useEffect(() => {
    if (!user) return;
    loadHistory();
  }, [user]);

  async function loadHistory() {
    try {
      const list = await api.listHistory();
      setHistory(list);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleSelectAnalysis(id) {
    setError('');
    try {
      const detail = await api.getAnalysis(id);
      setActiveAnalysis(detail);
      setResultsMinimized(false);
      setTitle(detail.title || '');
      setFilename(detail.filename || '');
      setCode(detail.sourceCode || '');
      setSelectedIssueId(null);
      setSelectedLine(null);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleComparePick(id) {
    if (!baselineId) {
      setBaselineId(id);
      return;
    }
    if (baselineId === id) {
      setBaselineId(null);
      return;
    }
    setError('');
    try {
      const result = await api.compareRuns(baselineId, id);
      setComparison(result);
      setCompareMode(false);
      setBaselineId(null);
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleAnalyze() {
    setError('');
    setAnalyzing(true);
    try {
      const detail = await api.analyzeCode({
        title: title.trim() || undefined,
        filename: filename.trim() || undefined,
        code,
        aiSettings,
      });
      setActiveAnalysis(detail);
      setResultsMinimized(false);
      setTitle(detail.title || '');
      setSelectedIssueId(null);
      setSelectedLine(detail.issues?.[0]?.lineNumber || null);
      await loadHistory();
    } catch (err) {
      setError(err.message);
    } finally {
      setAnalyzing(false);
    }
  }

  async function handleUploadFile(file) {
    setError('');
    setAnalyzing(true);
    try {
      const detail = await api.uploadAndAnalyze({
        file,
        title: title.trim() || file.name,
        aiSettings,
      });
      setActiveAnalysis(detail);
      setResultsMinimized(false);
      setTitle(detail.title || file.name);
      setFilename(detail.filename || file.name);
      setCode(detail.sourceCode || '');
      setSelectedIssueId(null);
      setSelectedLine(detail.issues?.[0]?.lineNumber || null);
      await loadHistory();
    } catch (err) {
      setError(err.message);
    } finally {
      setAnalyzing(false);
    }
  }

  async function handleDeleteAnalysis(id) {
    setError('');
    try {
      await api.deleteAnalysis(id);
      if (activeAnalysis?.id === id) {
        setActiveAnalysis(null);
      }
      await loadHistory();
    } catch (err) {
      setError(err.message);
    }
  }

  async function handleLogout() {
    try {
      await api.logout();
    } catch {
      // Ignore logout network error when clearing local token
    }
    setStoredToken('');
    setUser(null);
    setHistory([]);
    setActiveAnalysis(null);
    setCode('');
    setTitle('');
    setFilename('');
  }

  function handleNewAnalysis() {
    setActiveAnalysis(null);
    setResultsMinimized(false);
    setTitle('');
    setFilename('');
    setCode('');
    setSelectedIssueId(null);
    setSelectedLine(null);
    setCompareMode(false);
    setBaselineId(null);
    setError('');
  }

  if (checkingSession) {
    return (
      <div className="empty-state" style={{ paddingTop: 120 }}>
        Loading ACQAS workspace...
      </div>
    );
  }

  if (!user) {
    return <AuthScreen onAuthenticated={(u) => setUser(u)} />;
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-brand">
          <ShieldCheck size={20} color="#3b82f6" />
          <span>ACQAS</span>
          <small>Automated Code Quality Analysis</small>
        </div>

        <div className="topbar-actions">
          <button
            type="button"
            className="btn btn-secondary"
            style={{ padding: '6px 12px', fontSize: 13 }}
            onClick={() => setShowAiModal(true)}
          >
            <Sliders size={14} />
            AI Engine ({aiSettings.provider})
          </button>

          <span className="user-chip">
            <UserIcon size={14} />
            {user.username}
          </span>

          <button
            type="button"
            className="btn btn-ghost"
            style={{ padding: '6px 10px', fontSize: 13 }}
            onClick={handleLogout}
          >
            <LogOut size={14} />
            Sign Out
          </button>
        </div>
      </header>

      <div className="workspace">
        <Sidebar
          history={history}
          activeId={activeAnalysis?.id}
          compareMode={compareMode}
          baselineId={baselineId}
          onToggleCompareMode={() => {
            setCompareMode((prev) => !prev);
            setBaselineId(null);
          }}
          onSelectAnalysis={handleSelectAnalysis}
          onSelectBaseline={handleComparePick}
          onDeleteAnalysis={handleDeleteAnalysis}
          onNewAnalysis={handleNewAnalysis}
        />

        <main className="main-content">
          {error && <div className="error-banner">{error}</div>}

          <CodeWorkbench
            title={title}
            filename={filename}
            code={code}
            issues={activeAnalysis?.issues}
            selectedLine={selectedLine}
            analyzing={analyzing}
            expanded={resultsMinimized && Boolean(activeAnalysis)}
            onTitleChange={setTitle}
            onCodeChange={(next) => {
              setCode(next);
              if (activeAnalysis) {
                setSelectedLine(null);
              }
            }}
            onAnalyze={handleAnalyze}
            onUploadFile={handleUploadFile}
          />

          <ResultsPanel
            analysis={activeAnalysis}
            selectedIssueId={selectedIssueId}
            minimized={resultsMinimized}
            onToggleMinimize={() => setResultsMinimized((prev) => !prev)}
            onSelectIssue={(issue) => {
              setSelectedIssueId(issue.id);
              setSelectedLine(issue.lineNumber);
            }}
          />
        </main>
      </div>

      {comparison && (
        <CompareModal comparison={comparison} onClose={() => setComparison(null)} />
      )}

      {showAiModal && (
        <AiSettingsModal
          settings={aiSettings}
          onSave={(next) => {
            saveAiSettings(next);
            setAiSettings(next);
          }}
          onClose={() => setShowAiModal(false)}
        />
      )}
    </div>
  );
}
