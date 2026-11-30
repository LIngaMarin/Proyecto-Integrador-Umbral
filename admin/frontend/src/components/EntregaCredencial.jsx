import { useEffect, useRef } from 'react'

export default function EntregaCredencial({ acceso, cerrar }) {
  const dialogo = useRef(null)
  useEffect(() => {
    if (acceso && !dialogo.current.open) dialogo.current.showModal()
    if (!acceso && dialogo.current.open) dialogo.current.close()
  }, [acceso])
  return <dialog className="credencial-dialogo" ref={dialogo} onClose={cerrar}>
    <h2>Acceso actualizado</h2>
    <p>{acceso?.email}</p>
    {acceso?.clave ? <p>Contraseña generada <code>{acceso.clave}</code></p> : <p>Se guardó la contraseña que asignaste.</p>}
    <p>Entrega el acceso directamente a la persona. Esta operación no envía correo.</p>
    <button type="button" onClick={() => dialogo.current.close()}>Listo</button>
  </dialog>
}
