import { Panel } from '@/components/ui/Panel';

import { money, PLANS } from './shared';

export function PlansTab() {
  return (
    <>
      <div className="mb-6 grid overflow-hidden rounded-2xl border border-line bg-surface max-md:divide-y md:grid-cols-3 md:divide-x divide-line">
        {(['BRONZE', 'SILVER', 'GOLD'] as const).map((tier) => {
          const plan = PLANS[tier];
          return (
            <section key={tier} className="p-6">
              <h2 className="text-lg">{plan.name}</h2>
              <p className="mt-1 font-display text-3xl font-bold tracking-tight">{money(plan.price ?? 0)}</p>
              <p className="text-sm text-muted">por mês</p>
              <p className="mt-4">{plan.text}</p>
              <ul className="mt-4 list-disc space-y-1.5 pl-5 text-muted marker:text-edge">
                {plan.gives.map((item) => <li key={item}>{item}</li>)}
              </ul>
            </section>
          );
        })}
      </div>
      <Panel title="Créditos por clique">
        <p className="max-w-[70ch] text-muted">
          O lugar coloca um saldo antes, de R$ 100 ou R$ 300 por exemplo, e paga só quando alguém toca para ver no mapa ou abrir a recomendação. Cada clique custa R$ 0,75, a não ser que o cadastro tenha outro valor. Quando o saldo acaba, o anúncio pausa sozinho.
        </p>
      </Panel>
    </>
  );
}
