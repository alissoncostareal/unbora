'use client';

import type { ReactNode } from 'react';

import { Button } from './Button';
import { Modal } from './Modal';

export interface ConfirmModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: () => void | Promise<void>;
  title: string;
  description: ReactNode;
  confirmLabel?: string;
  cancelLabel?: string;
  variant?: 'danger' | 'primary';
  isLoading?: boolean;
}

export function ConfirmModal({
  isOpen,
  onClose,
  onConfirm,
  title,
  description,
  confirmLabel = 'Excluir',
  cancelLabel = 'Cancelar',
  variant = 'danger',
  isLoading = false,
}: ConfirmModalProps) {
  if (!isOpen) return null;
  return (
    <Modal title={title} onClose={onClose} busy={isLoading}>
      <div className="text-muted">{description}</div>
      <div className="mt-7 flex flex-wrap justify-end gap-2.5">
        <Button variant="outline" onClick={onClose} disabled={isLoading}>{cancelLabel}</Button>
        <Button variant={variant} onClick={() => void onConfirm()} disabled={isLoading}>{isLoading ? 'Processando...' : confirmLabel}</Button>
      </div>
    </Modal>
  );
}
