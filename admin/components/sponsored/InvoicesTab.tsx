import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { DataTable, DataTableCell, DataTableEmpty, DataTableHead, DataTableHeaderCell, DataTableRow } from '@/components/ui/DataTable';
import { Panel } from '@/components/ui/Panel';
import type { SponsoredInvoiceItem } from '@/lib/api';

import { day, INVOICE, METHOD, money } from './shared';

export function InvoicesTab({ invoices, loading, canManage, onPaid, onPix }: {
  invoices: SponsoredInvoiceItem[];
  loading: boolean;
  canManage: boolean;
  onPaid: (id: string) => void;
  onPix: (invoice: SponsoredInvoiceItem) => void;
}) {
  return (
    <Panel flush>
      <DataTable>
        <DataTableHead>
          <DataTableHeaderCell>Lugar</DataTableHeaderCell>
          <DataTableHeaderCell>Referência</DataTableHeaderCell>
          <DataTableHeaderCell className="text-right">Valor</DataTableHeaderCell>
          <DataTableHeaderCell>Vencimento</DataTableHeaderCell>
          <DataTableHeaderCell>Forma</DataTableHeaderCell>
          <DataTableHeaderCell>Situação</DataTableHeaderCell>
          <DataTableHeaderCell><span className="sr-only">Ações</span></DataTableHeaderCell>
        </DataTableHead>
        <tbody>
          {invoices.length === 0 ? <DataTableEmpty colSpan={7}>{loading ? 'Carregando...' : 'Nenhuma fatura ainda.'}</DataTableEmpty> : invoices.map((invoice) => (
            <DataTableRow key={invoice.id}>
              <DataTableCell className="font-semibold">{invoice.placeName}</DataTableCell>
              <DataTableCell>
                <p className="whitespace-nowrap">{invoice.referencePeriod || 'Mensalidade'}</p>
                {invoice.notes ? <p className="min-w-40 text-sm text-muted">{invoice.notes}</p> : null}
              </DataTableCell>
              <DataTableCell className="text-right font-semibold whitespace-nowrap tabular-nums">{money(Number(invoice.amount))}</DataTableCell>
              <DataTableCell className="whitespace-nowrap tabular-nums">{day(invoice.dueDate)}</DataTableCell>
              <DataTableCell className="whitespace-nowrap">{METHOD[invoice.paymentMethod] ?? invoice.paymentMethod}</DataTableCell>
              <DataTableCell><Badge variant={INVOICE[invoice.status].tone}>{INVOICE[invoice.status].label}</Badge></DataTableCell>
              <DataTableCell>
                <div className="flex justify-end gap-1.5">
                  {invoice.pixCopyPaste && invoice.status !== 'PAID' ? <Button variant="ghost" onClick={() => onPix(invoice)}>Ver PIX</Button> : null}
                  {canManage && invoice.status !== 'PAID' ? <Button variant="outline" onClick={() => onPaid(invoice.id)}>Marcar como paga</Button> : null}
                </div>
              </DataTableCell>
            </DataTableRow>
          ))}
        </tbody>
      </DataTable>
    </Panel>
  );
}
