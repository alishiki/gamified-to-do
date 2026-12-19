import { RetryButton } from "./RetryButton";

interface ColdStartStateProps {
  checking: boolean;
  retryCount: number;
  onRetry: () => void;
}

export function ColdStartState({
  checking,
  retryCount,
  onRetry,
}: ColdStartStateProps) {
  const message = checking
    ? retryCount === 0
      ? "Acordando seu jardim... isso pode levar até um minuto."
      : `Tentando conectar novamente (${retryCount + 1} de 3)...`
    : "Não foi possível conectar agora. Você pode tentar novamente.";

  return (
    <section
      className="connection-card connection-card--waiting"
      aria-labelledby="connection-title"
    >
      <div className="garden-mark garden-mark--waiting" aria-hidden="true">
        <span>✿</span>
      </div>
      <p className="eyebrow">Jardim de Tarefas</p>
      <h1 id="connection-title">Um instante, por favor</h1>
      <p className="connection-copy" role="status" aria-live="polite">
        {message}
      </p>
      {!checking && <RetryButton onClick={onRetry} />}
    </section>
  );
}
