import { Observable, from } from 'rxjs';
import Swal from 'sweetalert2';

const COTE_MAX = 1600;
const POIDS_MAX = 5 * 1024 * 1024;

/** Photo de téléphone ramenée à une taille raisonnable : elle part vite, même avec peu de réseau. Un autre fichier ne change pas. */
export function alleger(fichier: File, coteMax = COTE_MAX): Observable<File> {
  return from(reduire(fichier, coteMax));
}

async function reduire(fichier: File, coteMax: number): Promise<File> {
  if (fichier.type.startsWith('image/')) {
    try {
      const image = await createImageBitmap(fichier);
      const echelle = Math.min(1, coteMax / Math.max(image.width, image.height));
      if (echelle < 1 || !['image/jpeg', 'image/png'].includes(fichier.type)) {
        const toile = document.createElement('canvas');
        toile.width = Math.round(image.width * echelle);
        toile.height = Math.round(image.height * echelle);
        toile.getContext('2d')?.drawImage(image, 0, 0, toile.width, toile.height);
        const contenu = await new Promise<Blob | null>((ok) => toile.toBlob(ok, 'image/jpeg', 0.85));
        if (contenu) return new File([contenu], fichier.name.replace(/\.[^.]+$/, '') + '.jpg', { type: 'image/jpeg' });
      }
    } catch {
      // Image illisible par le navigateur : le serveur dira ce qui ne va pas.
    }
  }
  if (fichier.size > POIDS_MAX) throw new Error('Le fichier dépasse la taille maximale autorisée (5 Mo).');
  return fichier;
}

/** Montre un document dans une fenêtre, avec un bouton pour le télécharger. */
export function montrerDocument(contenu: Blob, nom: string): void {
  const url = URL.createObjectURL(contenu);
  const corps = document.createElement(contenu.type.startsWith('image/') ? 'img' : 'iframe');
  corps.src = url;
  corps.setAttribute('style', contenu.type.startsWith('image/') ? 'max-width:100%;max-height:65vh' : 'width:100%;height:65vh;border:0');
  Swal.fire({ titleText: nom, html: corps, width: 720, showCancelButton: true, confirmButtonText: 'Télécharger', cancelButtonText: 'Fermer', didDestroy: () => setTimeout(() => URL.revokeObjectURL(url), 1000) }).then(
    (r) => {
      if (!r.isConfirmed) return;
      lancer(url, nom);
    }
  );
}

/** Télécharge sans montrer : le navigateur ne sait pas afficher un classeur. */
export function telecharger(contenu: Blob, nom: string): void {
  const url = URL.createObjectURL(contenu);
  lancer(url, nom);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function lancer(url: string, nom: string): void {
  const lien = document.createElement('a');
  lien.href = url;
  lien.download = nom;
  lien.click();
}
