import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import {
  DataTable,
  DataTableCell,
  DataTableEmpty,
  DataTableHead,
  DataTableHeaderCell,
  DataTableRow,
} from '@/components/ui/DataTable';
import { Panel } from '@/components/ui/Panel';
import { Stats } from '@/components/ui/StatCard';
import { fetchJson, getServerToken } from '@/lib/server-api';
import type { PublicUser, UserStats } from '@/lib/types';

const PLATFORMS: Record<string, string> = { web: 'Site', android: 'Android', ios: 'iPhone', google: 'Google' };

function formatDate(value?: string) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

export default async function UsersPage() {
  let users: PublicUser[] = [];
  let stats: UserStats = { total: 0, guests: 0, registered: 0, activeToday: 0 };
  let error: string | null = null;
  const token = await getServerToken();

  try {
    [users, stats] = await Promise.all([
      fetchJson<PublicUser[]>('/users', token),
      fetchJson<UserStats>('/users/stats', token),
    ]);
  } catch (e) {
    error = e instanceof Error ? e.message : 'Erro ao carregar dados';
  }

  const registeredUsers = users.filter((user) => !user.isGuest);

  return (
    <>
      <PageHeader
        description="Quem criou conta no site ou no app."
      />

      {error ? (
        <Alert variant="error">
          <strong>Backend desconectado.</strong> Verifique a conexão com a API.
          <div className="mt-2 text-sm opacity-85">{error}</div>
        </Alert>
      ) : (
        <>
          <Stats
            items={[
              { label: 'Com conta', value: stats.registered },
              { label: 'Convidados', value: stats.guests },
              { label: 'Ativos hoje', value: stats.activeToday },
            ]}
          />

          <Panel
            title={`${registeredUsers.length} pessoas com conta`}
            flush
          >
            <DataTable>
              <DataTableHead>
                <DataTableHeaderCell>Nome</DataTableHeaderCell>
                <DataTableHeaderCell>E-mail</DataTableHeaderCell>
                <DataTableHeaderCell>Plataforma</DataTableHeaderCell>
                <DataTableHeaderCell>Último acesso</DataTableHeaderCell>
                <DataTableHeaderCell>Conta criada</DataTableHeaderCell>
              </DataTableHead>
              <tbody>
                {registeredUsers.length === 0 ? (
                  <DataTableEmpty colSpan={5}>
                    Nenhum usuário cadastrado registrado até o momento.
                  </DataTableEmpty>
                ) : (
                  registeredUsers.map((user) => (
                    <DataTableRow key={user.id}>
                      <DataTableCell>
                        <p className="font-semibold text-ink">{user.name}</p>
                      </DataTableCell>
                      <DataTableCell className=" text-muted">
                        {user.email || '—'}
                      </DataTableCell>
                      <DataTableCell>
                        {user.platform ? PLATFORMS[user.platform.toLowerCase()] ?? user.platform : 'Site'}
                      </DataTableCell>
                      <DataTableCell className="text-sm text-muted">
                        {formatDate(user.lastSeenAt)}
                      </DataTableCell>
                      <DataTableCell className="text-sm text-muted">
                        {formatDate(user.createdAt)}
                      </DataTableCell>
                    </DataTableRow>
                  ))
                )}
              </tbody>
            </DataTable>
          </Panel>
        </>
      )}
    </>
  );
}
