'use client';

import { FormEvent, useEffect, useState } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import {
  DataTable,
  DataTableCell,
  DataTableHead,
  DataTableHeaderCell,
  DataTableLoading,
  DataTableRow,
} from '@/components/ui/DataTable';
import { Field, inputClassName } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import { createPortalUser, getPortalUsers, type PortalUser } from '@/lib/api';
import { ROLE_LABELS } from '@/lib/auth';
import { useSession } from '@/lib/useSession';

function formatDate(value?: string) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

export default function TeamAdminPage() {
  const session = useSession();
  const [items, setItems] = useState<PortalUser[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    name: '',
    email: '',
    password: '',
    role: 'admin' as 'admin' | 'consultor',
  });

  async function load() {
    setLoading(true);
    setError(null);
    try {
      setItems(await getPortalUsers());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao carregar equipe do portal.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      await createPortalUser(form);
      setSuccess(`Membro "${form.name}" criado com sucesso.`);
      setForm({ name: '', email: '', password: '', role: 'admin' });
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao criar usuário');
    } finally {
      setSubmitting(false);
    }
  }

  if (session?.role !== 'superadmin') {
    return (
      <>
        <PageHeader
          description="Gerenciamento de administradores e consultores com acesso ao painel."
        />
        <div className="rounded-lg border border-line bg-surface p-12 text-center ">
          <div className="mx-auto mb-3 grid size-12 place-items-center rounded-lg bg-raised text-ink">
            <svg className="size-6" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <rect x="3" y="11" width="18" height="11" rx="0" ry="0" />
              <path d="M7 11V7a5 5 0 0 1 10 0v4" />
            </svg>
          </div>
          <h3 className="text-base font-semibold text-ink">Acesso Restrito</h3>
          <p className="mt-1 text-sm text-muted max-w-md mx-auto">
            Apenas a conta de <strong>Superadmin</strong> possui permissão para cadastrar e gerenciar membros da equipe.
          </p>
        </div>
      </>
    );
  }

  return (
    <>
      <PageHeader
        description="Quem entra neste painel e o que cada um pode fazer."
      />

      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      <div className="grid items-start lg:grid-cols-12 lg:gap-6">
        <div className="lg:col-span-5">
          <Panel
            title="Nova pessoa"
          >
            <form onSubmit={onSubmit} className="grid gap-4">
              <Field label="Nome">
                <input
                  required
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  className={inputClassName}
                />
              </Field>

              <Field label="E-mail">
                <input
                  required
                  type="email"
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  className={inputClassName}
                />
              </Field>

              <Field label="Senha provisória" hint="Pelo menos 6 caracteres">
                <input
                  required
                  type="password"
                  minLength={6}
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  className={inputClassName}
                />
              </Field>

              <Field label="Acesso">
                <select
                  value={form.role}
                  onChange={(e) =>
                    setForm({ ...form, role: e.target.value as 'admin' | 'consultor' })
                  }
                  className={inputClassName}
                >
                  <option value="admin">Administrador, edita tudo</option>
                  <option value="consultor">Consultor, só lê</option>
                </select>
              </Field>

              <Button type="submit" disabled={submitting} className="mt-2 w-full">
                {submitting ? 'Cadastrando...' : 'Adicionar'}
              </Button>
            </form>
          </Panel>
        </div>
        <div className="lg:col-span-7">
          <Panel
            title={`Equipe (${items.length})`}
            flush
          >
            {loading ? (
              <DataTableLoading>Carregando...</DataTableLoading>
            ) : items.length === 0 ? (
              <p className="px-5 py-12 text-center text-sm text-muted">
                Só o superadmin por enquanto.
              </p>
            ) : (
              <DataTable>
                <DataTableHead>
                  <DataTableHeaderCell>Nome</DataTableHeaderCell>
                  <DataTableHeaderCell>E-mail</DataTableHeaderCell>
                  <DataTableHeaderCell>Acesso</DataTableHeaderCell>
                  <DataTableHeaderCell>Cadastro</DataTableHeaderCell>
                </DataTableHead>
                <tbody>
                  {items.map((item) => (
                    <DataTableRow key={item.id}>
                      <DataTableCell>
                        <p className="font-semibold text-ink">{item.name}</p>
                      </DataTableCell>
                      <DataTableCell className="text-muted">
                        {item.email}
                      </DataTableCell>
                      <DataTableCell>
                        {ROLE_LABELS[item.role] || item.role}
                      </DataTableCell>
                      <DataTableCell className="text-sm text-muted">
                        {formatDate(item.createdAt)}
                      </DataTableCell>
                    </DataTableRow>
                  ))}
                </tbody>
              </DataTable>
            )}
          </Panel>
        </div>
      </div>
    </>
  );
}
