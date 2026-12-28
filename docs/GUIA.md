# Guía de uso

## Primera vez

Al abrir Criba, toca **Dar acceso a mis fotos**. Si solo le das acceso a algunas, funcionará con esas y verás un aviso en el inicio para ampliarlo.

Antes de limpiar en serio, prueba con un par de fotos sin importancia. Si usas Google Fotos con copia de seguridad, mira también qué pasa con la copia de la nube: Criba solo actúa sobre el móvil y no controla lo que haga Google Fotos.

## Elegir qué revisar

En la pantalla de inicio ves cuántos elementos quedan por revisar y cuánto ocupan. Toca **Filtros y orden** para acotar con:

- **Todo, Fotos o Vídeos.**
- **Orden:** aleatorio, más pesadas o más ligeras primero, más recientes o más antiguas primero.
- **Fechas:** un rango, o un solo día si eliges solo uno.
- **Álbumes:** uno o varios, con lo que ocupa cada uno.
- **Volver a ver las conservadas:** incluye también lo que ya decidiste conservar.

Los cambios se aplican al momento: **Listo** cierra el panel y te dice cuántas quedan. **Quitar filtros** los borra todos sin tocar el orden.

Los filtros se combinan entre sí y se guardan. Para liberar espacio rápido, elige **Vídeos** y **Más pesadas primero**.

## Deslizar

![Borrar, conservar, decidir luego y abrir en Google Fotos](img/gestos.png)

| Gesto | Qué hace |
| --- | --- |
| Izquierda | Marca para borrar |
| Derecha | Conserva |
| Arriba | Decidir luego: sigue pendiente y volverá a salir |
| Abajo | Abre en Google Fotos, sin decidir nada |

El gesto cuenta si sueltas pasado el 35 % del ancho, o el 22 % del alto hacia arriba y hacia abajo. El móvil vibra al cruzar ese punto y el icono se rellena. Si sueltas antes, la tarjeta vuelve a su sitio.

**Conservar o decidir luego.** Lo que conservas queda decidido: cuenta en las estadísticas y no vuelve a salir, salvo que actives **Volver a ver las conservadas**. Lo que dejas para luego sigue por revisar. Sale de la ronda actual y vuelve a aparecer la próxima vez que toques **Empezar**, sin ningún plazo de espera.

Puedes deslizar en toda la zona entre la barra superior y los botones, no solo encima de la foto. Los botones de abajo sirven para borrar, deshacer, decidir luego y conservar. **Deshacer** se puede repetir hasta el principio de la sesión.

- **Fotos:** toca para verla en grande. Ahí amplías con dos dedos o con doble toque, y otro toque la cierra.
- **Vídeos:** toca para pausar o seguir. Empiezan sin sonido; actívalo con el icono del altavoz. La barra sirve para avanzar.

Si no tienes Google Fotos, se abre otra galería.

## Duplicados y parecidas

En el inicio, toca **Duplicados y parecidas**. Busca en toda la galería, sin tener en cuenta los filtros.

![Copias idénticas, fotos parecidas y un grupo en grande](img/duplicados.png)

- **Idénticas:** fotos y vídeos con el mismo contenido, aunque cambien el nombre o la carpeta. Criba propone quedarse con la de la cámara y, si no la hay, con la más antigua.
- **Parecidas:** solo fotos. Junta las ráfagas, hechas con pocos segundos de diferencia, y las versiones de una misma foto con otra calidad o tamaño. Puede equivocarse, así que aquí no propone nada: eliges tú.

Toca las que quieras conservar, una, varias o todas. En cuanto eliges una, las demás del grupo quedan para descartar. Si no eliges ninguna, el grupo se queda como está.

Mantén pulsada una para verla en grande. Ahí deslizas a los lados para pasar por las demás del grupo, y debajo tienes sus miniaturas con lo que pasará con cada una. **Conservar** y **Descartar** deciden la que estás viendo; la última que se queda no se puede descartar.

El botón de abajo de la lista aplica lo elegido en todos los grupos de esa pestaña. Lo descartado pasa a la lista de revisión, donde aún puedes rescatarlo. Los grupos ya decididos no vuelven a salir, salvo que aparezca otra foto que encaje. Lo elegido se pierde si vuelves al inicio sin aplicarlo.

La primera búsqueda de parecidas tarda más, porque hay que mirar todas las fotos. Si sales a medias, sigue donde se quedó.

Android no enseña a Criba la ubicación guardada dentro de las fotos. Por eso, dos copias que solo se distingan en eso saldrán como idénticas.

## Revisar y borrar

Lo marcado sigue intacto en el móvil hasta que lo confirmas. Llegas a la lista desde el icono de la papelera, arriba a la derecha, o desde el inicio.

1. Toca un elemento para conservarlo, o mantén pulsado para verlo en grande.
2. Toca **Mover a la papelera** y confirma en el aviso de Android. Si hay más de 1000 elementos, el aviso sale varias veces.

Puedes salir sin confirmar: la lista se queda guardada.

A veces Android acepta el borrado pero no consigue mover algún archivo a la papelera. En ese caso Criba te avisa y te ofrece borrarlo definitivamente. Así no se puede recuperar, por lo que siempre lo pregunta antes. Si puedes, [infórmanos](#informar-de-un-fallo) con el registro: anota de qué tipo son esos archivos, sin su nombre.

## Recuperar algo

Lo borrado pasa a la papelera de Android y se elimina solo a los 30 días. Hasta entonces puedes restaurarlo desde una app de galería que muestre esa papelera. Al restaurarlo, Criba lo vuelve a contar como pendiente de revisar.

El espacio no queda libre hasta que se vacía la papelera.

## Informar de un fallo

En el inicio, toca **Informar de un fallo**. Verás el registro completo, tal como se exporta: versión de Criba y de Android, modelo del móvil, pantallas abiertas, cantidades, tiempos y errores. No lleva fotos, nombres, álbumes, rutas ni fechas.

1. Toca **Guardar** y elige dónde dejar el archivo.
2. Toca **Abrir un issue**, que abre GitHub en el navegador, y adjunta ahí el archivo.

Criba no envía nada por su cuenta. **Vaciar registro** lo borra del móvil.

## Preguntas frecuentes

**¿Se borran también de Google Fotos?** Depende de Google Fotos y de tu copia de seguridad. Compruébalo con una foto sin importancia.

**¿Salen las fotos de la carpeta privada de Google Fotos?** No, Android no deja que otras apps las vean. Las archivadas sí deberían salir si siguen en el móvil.

**¿Salen las que solo están en la nube?** No, Criba solo ve lo que hay en el móvil.

**¿Por qué Criba no ha podido mover algo a la papelera?** Lo decide Android, y no da el motivo. Puedes borrarlo definitivamente desde el aviso o [informar del fallo](#informar-de-un-fallo).

**¿Por qué dos fotos casi iguales no salen como parecidas?** Las ráfagas solo se juntan si hay menos de 10 segundos entre una foto y otra. Con más tiempo, solo salen si son la misma foto con otra calidad o tamaño.

**¿Por qué no aparece una foto?** Puede que ya la revisaras, que un filtro la deje fuera o que Criba no tenga acceso a ella.
