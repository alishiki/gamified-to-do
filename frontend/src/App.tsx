import { useCallback, useEffect, useRef, useState } from "react";
import { ColdStartState } from "./components/ColdStartState";
import { ConnectedState } from "./components/ConnectedState";
import {
  checkApiHealthWithRetries,
  getApiHealth,
} from "./services/apiHealth";

function App() {
  const [connection, setConnection] = useState<"checking" | "connected" | "unavailable">(
    "checking",
  );
  const [retryCount, setRetryCount] = useState(0);
  const activeRequest = useRef<AbortController | null>(null);

  const checkConnection = useCallback(async () => {
    activeRequest.current?.abort();
    const controller = new AbortController();
    activeRequest.current = controller;
    setConnection("checking");
    setRetryCount(0);

    try {
      await checkApiHealthWithRetries(
        controller.signal,
        getApiHealth,
        undefined,
        (attempt) => setRetryCount(attempt),
      );
      if (!controller.signal.aborted) {
        setConnection("connected");
      }
    } catch {
      if (!controller.signal.aborted) {
        setConnection("unavailable");
      }
    } finally {
      if (activeRequest.current === controller) {
        activeRequest.current = null;
      }
    }
  }, []);

  useEffect(() => {
    void checkConnection();
    return () => activeRequest.current?.abort();
  }, [checkConnection]);

  return (
    <main className="page-shell">
      {connection === "connected" ? (
        <ConnectedState />
      ) : (
        <ColdStartState
          checking={connection === "checking"}
          retryCount={retryCount}
          onRetry={() => void checkConnection()}
        />
      )}
      <footer className="page-footer">Cada pequeno passo merece florescer.</footer>
    </main>
  );
}

export default App;
