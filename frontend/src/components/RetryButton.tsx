interface RetryButtonProps {
  onClick: () => void;
}

export function RetryButton({ onClick }: RetryButtonProps) {
  return (
    <button
      className="retry-button"
      type="button"
      onClick={onClick}
    >
      Tentar novamente
    </button>
  );
}
