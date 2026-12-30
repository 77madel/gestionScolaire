import type { GuideRole } from '../guide/guide-content';

/** Guide de l'étudiant : celui de l'école parle de classe et de bulletins. */
export const GUIDE_ETUDIANT: GuideRole = {
  intro: 'Bienvenue dans ton espace étudiant : retrouve ton dossier, tes cours, tes résultats et tes paiements.',
  sections: [
    { icone: 'user', titre: 'Dossier', description: "Consulte ton inscription et ta carte d'étudiant.", lien: '/espace-eleve/dossier', libelleLien: 'Voir mon dossier' },
    { icone: 'clock', titre: 'Emploi du temps', description: 'Consulte les séances de tes groupes, avec la salle et l’enseignant.', lien: '/espace-eleve/emploi-du-temps', libelleLien: "Voir l'emploi du temps" },
    { icone: 'folder', titre: 'Mes cours', description: 'Retrouve les documents, le cahier de textes et les devoirs à remettre.', lien: '/espace-eleve/cours', libelleLien: 'Voir mes cours' },
    { icone: 'calendar', titre: 'Absences', description: 'Consulte tes absences et envoie un justificatif.', lien: '/espace-eleve/absences', libelleLien: 'Voir mes absences' },
    { icone: 'edit-3', titre: 'Évaluations et résultats', description: 'Consulte tes notes, tes crédits et tes relevés publiés.', lien: '/espace-eleve/bulletins', libelleLien: 'Voir mes résultats' },
    { icone: 'dollar-sign', titre: 'Paiements', description: 'Consulte ce qui est payé, ce qui reste à payer et tes reçus.', lien: '/espace-eleve/paiements', libelleLien: 'Voir mes paiements' },
    { icone: 'book-open', titre: 'Stage et mémoire', description: 'Propose un thème et dépose ton mémoire.', lien: '/espace-eleve/memoire', libelleLien: 'Voir mon mémoire' },
    { icone: 'book', titre: 'Bibliothèque', description: 'Cherche un livre, réserve-le et suis tes prêts.', lien: '/espace-eleve/bibliotheque', libelleLien: 'Voir la bibliothèque' },
    { icone: 'message-square', titre: 'Demandes et réclamations', description: 'Demande une attestation ou conteste une note, et suis la réponse.', lien: '/espace-eleve/demandes', libelleLien: 'Faire une demande' },
  ],
};
