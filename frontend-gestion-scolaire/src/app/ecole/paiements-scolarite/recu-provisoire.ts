import { PreparationCaisseDto, RecuGarde } from '@core';

const echapper = (texte: string): string => texte.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const francs = (n: number): string => `${n.toLocaleString('fr-FR').replace(/\s/g, ' ')} FCFA`;

/** Reçu remis sans internet : fait sur l'appareil, il porte déjà son numéro définitif. */
export function pageDuRecu(r: RecuGarde, p: PreparationCaisseDto): string {
  const [jour, heure] = r.saisiLe.split('T');
  const lignes: [string, string][] = [
    ['Élève', r.envoi.eleveNom + (r.matricule ? `, ${r.matricule}` : '')], ['Classe', r.classe], ['Année scolaire', p.annee ?? ''],
    ['Reçu le', `${jour.split('-').reverse().join('/')} à ${heure.slice(0, 5)}, en espèces`],
  ];
  if (r.reste !== null) lignes.push(['Reste à payer', `${francs(r.reste)}, d'après le dernier compte connu`]);
  return `<!DOCTYPE html><html lang="fr"><head><meta charset="utf-8"><title>${echapper(r.numeroRecu)}</title><style>
    @page { size: A5 landscape; margin: 12mm } body { font-family: Arial, sans-serif; color: #111; font-size: 13px } h1 { font-size: 17px; margin: 0 } h2 { font-size: 15px; margin: 14px 0 8px }
    td { padding: 4px 14px 4px 0; vertical-align: top } .somme { font-size: 20px; font-weight: bold; border: 2px solid #111; padding: 8px 14px; display: inline-block; margin: 10px 0 }
    .bas { display: flex; justify-content: space-between; margin-top: 24px } small { color: #444 }</style></head><body>
    <h1>${echapper(p.ecole)}</h1><small>${echapper([p.adresse, p.telephone].filter(Boolean).join(', '))}</small>
    <h2>Reçu ${echapper(r.numeroRecu)}</h2><table>${lignes.map(([nom, valeur]) => `<tr><td>${nom}</td><td><strong>${echapper(valeur)}</strong></td></tr>`).join('')}</table>
    <div class="somme">${francs(r.envoi.montant)}</div><div class="bas"><small>Reçu donné sans internet, enregistré sous le même numéro au retour de la connexion.</small><span>Signature et cachet</span></div></body></html>`;
}

export function imprimerRecu(r: RecuGarde, p: PreparationCaisseDto): void {
  const cadre = document.createElement('iframe');
  cadre.setAttribute('style', 'position:fixed;width:0;height:0;border:0');
  cadre.srcdoc = pageDuRecu(r, p);
  cadre.onload = () => {
    cadre.contentWindow?.focus();
    cadre.contentWindow?.print();
    setTimeout(() => cadre.remove(), 60_000);
  };
  document.body.appendChild(cadre);
}
