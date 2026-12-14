import { useCallback, useEffect, useState } from 'react';
import { api } from './api/client';
import { ChatWorkspace } from './components/ChatWorkspace';
import { KnowledgePanel } from './components/KnowledgePanel';
import { ModelsPanel } from './components/ModelsPanel';
import { Sidebar, type WorkspaceTab } from './components/Sidebar';
import { ToolsPanel } from './components/ToolsPanel';
import type { ChatSession, ModelProviderConfig } from './types/agent';

export default function App() {
  const [activeTab, setActiveTab] = useState<WorkspaceTab>('chat');
  const [sessions, setSessions] = useState<ChatSession[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<number | null>(null);
  const [models, setModels] = useState<ModelProviderConfig[]>([]);
  const [selectedModelId, setSelectedModelId] = useState<number | undefined>(undefined);

  const loadSessions = useCallback(async () => {
    try {
      const list = await api.listSessions();
      setSessions(list);
    } catch {
      // backend may still be starting
    }
  }, []);

  const loadModels = useCallback(async () => {
    try {
      const list = await api.listModels();
      setModels(list);
      const def = list.find((m) => m.isDefault) ?? list[0];
      if (def) {
        setSelectedModelId((prev) => prev ?? def.id);
      }
    } catch {
      // ignore initial error
    }
  }, []);

  useEffect(() => {
    loadSessions();
    loadModels();
  }, [loadSessions, loadModels]);

  const handleNewSession = () => {
    setActiveSessionId(null);
  };

  const handleDeleteSession = async (id: number) => {
    await api.deleteSession(id);
    setSessions((prev) => prev.filter((s) => s.id !== id));
    if (activeSessionId === id) {
      setActiveSessionId(null);
    }
  };

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-slate-950 text-slate-100">
      <Sidebar
        activeTab={activeTab}
        onSelectTab={setActiveTab}
        sessions={sessions}
        activeSessionId={activeSessionId}
        onSelectSession={(id) => setActiveSessionId(id)}
        onNewSession={handleNewSession}
        onDeleteSession={handleDeleteSession}
      />

      {activeTab === 'chat' && (
        <ChatWorkspace
          sessionId={activeSessionId}
          onSessionCreated={(id) => {
            setActiveSessionId(id);
            loadSessions();
          }}
          onConversationUpdated={loadSessions}
          models={models}
          selectedModelId={selectedModelId}
          onSelectModelId={setSelectedModelId}
        />
      )}

      {activeTab === 'knowledge' && <KnowledgePanel />}
      {activeTab === 'tools' && <ToolsPanel />}
      {activeTab === 'models' && <ModelsPanel onModelsChanged={loadModels} />}
    </div>
  );
}
