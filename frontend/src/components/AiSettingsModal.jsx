import { useState } from 'react';
import { X } from 'lucide-react';

export default function AiSettingsModal({ settings, onSave, onClose }) {
  const [provider, setProvider] = useState(settings?.provider || 'auto');
  const [apiKey, setApiKey] = useState(settings?.apiKey || '');
  const [model, setModel] = useState(settings?.model || '');

  function handleSubmit(e) {
    e.preventDefault();
    onSave({ provider, apiKey: apiKey.trim(), model: model.trim() });
    onClose();
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" style={{ maxWidth: 480 }} onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h3>AI Engine Settings</h3>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            <X size={18} />
          </button>
        </div>

        <p style={{ margin: '0 0 16px', fontSize: 13, color: 'var(--text-muted)', lineHeight: 1.5 }}>
          ACQAS works automatically with its built-in multi-language analyzer. To use Gemini or
          OpenAI directly from this dashboard, pick a provider and optionally enter your API key
          (stored only in your browser).
        </p>

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="ai-provider">Provider</label>
            <select
              id="ai-provider"
              value={provider}
              onChange={(e) => setProvider(e.target.value)}
            >
              <option value="auto">Auto (Server Env Key or Built-in Fallback)</option>
              <option value="gemini">Google Gemini</option>
              <option value="openai">OpenAI / Compatible</option>
              <option value="fallback">Built-in Offline Heuristic Only</option>
            </select>
          </div>

          <div className="field">
            <label htmlFor="ai-key">API Key (Optional)</label>
            <input
              id="ai-key"
              type="password"
              placeholder="Leave blank to use server GEMINI_API_KEY / OPENAI_API_KEY"
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="ai-model">Model Name (Optional)</label>
            <input
              id="ai-model"
              type="text"
              placeholder="e.g. gemini-3.8-flash or gpt-4o-mini"
              value={model}
              onChange={(e) => setModel(e.target.value)}
            />
          </div>

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 18 }}>
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary">
              Save Settings
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
