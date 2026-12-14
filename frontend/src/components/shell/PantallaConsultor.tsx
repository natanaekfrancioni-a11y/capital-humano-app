'use client';

import { useRouter } from 'next/navigation';
import { Fragment, useCallback, useEffect, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { cerrarSesion, useSesionConsultor } from '@/lib/sesion';
import type { SesionConsultor } from '@/lib/tipos';
import { BarraSuperior } from './BarraSuperior';
import { TerminarCasoDeUsoContext } from './useSalir';
import { VolverProvider } from './Volver';

/**
 * Marco de todas las pantallas del consultor: exige haber ingresado por el CU001
 * y agrega la barra superior. Recibe el contenido como función para darle la sesión.
 */
export function PantallaConsultor({ children }: { children: (sesion: SesionConsultor) => ReactNode }) {
  const router = useRouter();
  const sesion = useSesionConsultor();

  useEffect(() => {
    if (sesion === null) router.replace('/');
  }, [sesion, router]);

  // Si el caso de uso terminó, al salir se reinicia el contenido de la pantalla.
  const casoDeUsoTerminado = useRef(false);
  const [version, setVersion] = useState(0);
  const terminarCasoDeUso = useCallback(() => {
    casoDeUsoTerminado.current = true;
  }, []);
  useLayoutEffect(() => {
    return () => {
      if (!casoDeUsoTerminado.current) return;
      casoDeUsoTerminado.current = false;
      setVersion((v) => v + 1);
    };
  }, []);

  function salir() {
    cerrarSesion();
    router.replace('/');
  }

  return (
    <VolverProvider>
      <BarraSuperior usuario={sesion?.nombreCompleto} alSalir={sesion ? salir : undefined} />
      <main className="px-3 py-6 sm:px-5 sm:py-10">
        {sesion ? (
          <TerminarCasoDeUsoContext.Provider value={terminarCasoDeUso}>
            <Fragment key={version}>{children(sesion)}</Fragment>
          </TerminarCasoDeUsoContext.Provider>
        ) : (
          <p className="mx-auto max-w-[72rem] px-2 text-grafito-claro" role="status">
            Verificando la sesión…
          </p>
        )}
      </main>
    </VolverProvider>
  );
}
