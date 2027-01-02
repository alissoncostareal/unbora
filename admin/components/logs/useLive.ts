import { useEffect } from 'react';

/** Chama agora e repete enquanto a aba estiver a vista. Ligar ou desligar a repeticao nao recarrega nada. */
export function useLive(load: () => Promise<unknown>, every: number, on = true) {
  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (!on) return;
    const timer = setInterval(() => {
      if (!document.hidden) void load();
    }, every);
    return () => clearInterval(timer);
  }, [load, every, on]);
}
