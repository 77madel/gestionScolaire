import Swal from 'sweetalert2';
import { optionsSures, protegerLesFenetres } from './fenetres';

describe('Fenêtres', () => {
  const piege = '<img src=x onerror=alert(1)>';

  it('un nom piégé reste du texte dans le titre, les boutons et les choix', () => {
    const o = optionsSures({ title: `Supprimer ${piege} ?`, confirmButtonText: piege, input: 'select', inputOptions: new Map([['a', piege]]), text: 'A & B' });
    expect(o.title as string).toBe('Supprimer &lt;img src=x onerror=alert(1)&gt; ?');
    expect(o.confirmButtonText).not.toContain('<');
    expect((o.inputOptions as Map<string, string>).get('a')).not.toContain('<');
    expect(o.text).toBe('A & B');
    expect((optionsSures({ inputOptions: { b: piege } }).inputOptions as Record<string, string>)['b']).not.toContain('<');
  });

  it('toutes les fenêtres sont protégées, et le titre se lit normalement', () => {
    const avant = Swal.fire;
    protegerLesFenetres();
    try {
      Swal.fire({ title: `Supprimer ${piege} & l'autre ?`, animation: false });
      const titre = Swal.getTitle()!;
      expect(titre.querySelector('img')).toBeNull();
      expect(titre.textContent).toBe(`Supprimer ${piege} & l'autre ?`);
    } finally {
      Swal.close();
      Swal.fire = avant;
    }
  });
});
