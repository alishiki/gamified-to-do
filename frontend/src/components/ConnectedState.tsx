export function ConnectedState() {
  return (
    <section
      className="connection-card connection-card--connected"
      aria-labelledby="connection-title"
    >
      <div className="garden-mark" aria-hidden="true">
        <span>✿</span>
      </div>
      <p className="eyebrow">Jardim de Tarefas</p>
      <h1 id="connection-title">Seu jardim está conectado</h1>
      <p className="connection-copy">
        A API está pronta. Um pequeno passo de cada vez faz o jardim florescer.
      </p>
      <p className="connection-badge">
        <span className="status-dot" aria-hidden="true" />
        Serviço conectado
      </p>
    </section>
  );
}
