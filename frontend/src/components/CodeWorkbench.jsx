import { useEffect, useRef, useState } from 'react';
import { Upload, Play, Code2, Eye, Pencil, Sparkles } from 'lucide-react';

const SAMPLE_CODE = `import java.sql.*;

public class AuthHelper {
    private static final String API_KEY = "sk-live-secret-token-9988";

    public User findUser(Connection conn, String username) {
        try {
            Statement st = conn.createStatement();
            String sql = "SELECT * FROM users WHERE username = '" + username + "'";
            ResultSet rs = st.executeQuery(sql);
            if (rs.next()) {
                System.out.println("Found user: " + username);
                return new User(rs.getString("username"));
            }
        } catch (Exception e) {
        }
        return null;
    }
}`;

export default function CodeWorkbench({
  title,
  filename,
  code,
  issues,
  selectedLine,
  analyzing,
  expanded,
  onTitleChange,
  onCodeChange,
  onAnalyze,
  onUploadFile,
}) {
  const [viewMode, setViewMode] = useState('edit');
  const fileInputRef = useRef(null);
  const lineRefs = useRef({});
  const textareaRef = useRef(null);
  const backdropRef = useRef(null);
  const gutterRef = useRef(null);

  // Switch to highlighted code view automatically when issues arrive
  useEffect(() => {
    if (issues && issues.length > 0 && !expanded) {
      setViewMode('highlight');
    }
  }, [issues, expanded]);

  // Switch straight to editable mode when user minimizes results to fix code
  useEffect(() => {
    if (expanded) {
      setViewMode('edit');
    }
  }, [expanded]);

  // Scroll to selected line when user clicks an issue in "What to fix"
  useEffect(() => {
    if (selectedLine && lineRefs.current[selectedLine]) {
      setViewMode('highlight');
      lineRefs.current[selectedLine].scrollIntoView({
        behavior: 'smooth',
        block: 'center',
      });
    }
  }, [selectedLine]);

  const issueByLine = new Map();
  (issues || []).forEach((issue) => {
    const start = issue.lineNumber || 1;
    const end = issue.endLineNumber && issue.endLineNumber >= start ? issue.endLineNumber : start;
    const rank = { CRITICAL: 4, HIGH: 3, MEDIUM: 2, LOW: 1 };
    for (let ln = start; ln <= end; ln++) {
      const existing = issueByLine.get(ln);
      if (!existing || rank[issue.severity] > rank[existing.severity]) {
        issueByLine.set(ln, issue);
      }
    }
  });

  const lines = (code || '').split(/\r?\n/);

  function handleFilePicked(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    onUploadFile(file);
    e.target.value = '';
  }

  function syncEditorScroll() {
    if (!textareaRef.current) return;
    const { scrollTop, scrollLeft } = textareaRef.current;
    if (backdropRef.current) {
      backdropRef.current.scrollTop = scrollTop;
      backdropRef.current.scrollLeft = scrollLeft;
    }
    if (gutterRef.current) {
      gutterRef.current.scrollTop = scrollTop;
    }
  }

  return (
    <section className="workbench-card">
      <div className="workbench-toolbar">
        <div className="toolbar-left">
          <Code2 size={18} color="#93c5fd" />
          <input
            className="title-input"
            type="text"
            placeholder="Snippet title or filename (optional)"
            value={title}
            onChange={(e) => onTitleChange(e.target.value)}
          />
          {filename && <span className="badge">{filename}</span>}
        </div>

        <div className="toolbar-right">
          {issues && (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setViewMode(viewMode === 'edit' ? 'highlight' : 'edit')}
            >
              {viewMode === 'edit' ? <Eye size={15} /> : <Pencil size={15} />}
              {viewMode === 'edit' ? 'Highlighted View' : 'Edit Code'}
            </button>
          )}

          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => {
              onTitleChange('AuthHelper.java');
              onCodeChange(SAMPLE_CODE);
              setViewMode('edit');
            }}
          >
            <Sparkles size={15} />
            Load Sample
          </button>

          <input
            ref={fileInputRef}
            type="file"
            style={{ display: 'none' }}
            onChange={handleFilePicked}
          />
          <button
            type="button"
            className="btn btn-secondary"
            disabled={analyzing}
            onClick={() => fileInputRef.current?.click()}
          >
            <Upload size={15} />
            Upload File
          </button>

          <button
            type="button"
            className="btn btn-primary"
            disabled={analyzing || !code.trim()}
            onClick={onAnalyze}
          >
            <Play size={15} />
            {analyzing ? 'Analyzing...' : 'Analyze'}
          </button>
        </div>
      </div>

      {viewMode === 'highlight' && code ? (
        <div className={`code-viewer ${expanded ? 'expanded' : ''}`}>
          {lines.map((lineText, idx) => {
            const lineNum = idx + 1;
            const lineIssue = issueByLine.get(lineNum);
            const isSelected = selectedLine === lineNum;
            const classes = [
              'code-line',
              lineIssue ? 'error-line-overlay' : '',
              lineIssue ? `issue-${lineIssue.severity}` : '',
              isSelected ? 'selected-line' : '',
            ]
              .filter(Boolean)
              .join(' ');
            return (
              <div
                key={lineNum}
                ref={(el) => {
                  lineRefs.current[lineNum] = el;
                }}
                className={classes}
                title={lineIssue ? `${lineIssue.severity}: ${lineIssue.title}` : undefined}
              >
                <span className="line-num">{lineNum}</span>
                <span className="line-text">{lineText || ' '}</span>
              </div>
            );
          })}
        </div>
      ) : (
        <div className={`editor-shell ${expanded ? 'expanded' : ''}`}>
          <div ref={gutterRef} className="editor-gutter" aria-hidden="true">
            {lines.map((_, idx) => {
              const lineNum = idx + 1;
              const hasIssue = issueByLine.has(lineNum);
              const isSelected = selectedLine === lineNum;
              return (
                <div
                  key={lineNum}
                  className={`editor-gutter-line ${hasIssue ? 'error-gutter' : ''} ${isSelected ? 'selected-gutter' : ''}`}
                >
                  {lineNum}
                </div>
              );
            })}
          </div>

          <div className="editor-main">
            <div ref={backdropRef} className="editor-backdrop" aria-hidden="true">
              {lines.map((lineText, idx) => {
                const lineNum = idx + 1;
                const lineIssue = issueByLine.get(lineNum);
                const isSelected = selectedLine === lineNum;
                return (
                  <div
                    key={lineNum}
                    className={`editor-backdrop-line ${lineIssue ? 'error-line-overlay' : ''} ${isSelected ? 'selected-line' : ''}`}
                  >
                    {lineText || ' '}
                  </div>
                );
              })}
            </div>

            <textarea
              ref={textareaRef}
              className="code-textarea-overlay"
              spellCheck={false}
              placeholder="Paste your code here in any programming language (Python, Java, JavaScript, TypeScript, C++, Go, Rust, SQL...) or click Upload File..."
              value={code}
              onScroll={syncEditorScroll}
              onChange={(e) => onCodeChange(e.target.value)}
            />
          </div>
        </div>
      )}
    </section>
  );
}
