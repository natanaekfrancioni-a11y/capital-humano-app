'use client';

import { useRouter } from 'next/navigation';
import { createContext, useCallback, useContext } from 'react';

/** Marca que el caso de uso de la pantalla terminó. */
export const TerminarCasoDeUsoContext = createContext<() => void>(() => {});

export function useTerminarCasoDeUso() {
  return useContext(TerminarCasoDeUsoContext);
}

/** Termina el caso de uso y vuelve a la pantalla principal. */
export function useSalir() {
  const router = useRouter();
  const terminar = useTerminarCasoDeUso();
  return useCallback(() => {
    terminar();
    router.push('/inicio');
  }, [terminar, router]);
}
