import { Role } from '@core';

export interface SectionGuide {
  icone: string;
  titre: string;
  description: string;
  /** Étapes ou points clés affichés en liste sous la description (facultatif). */
  etapes?: string[];
  /** Mise en avant (nouveauté) : carte sur toute la largeur avec un badge "Nouveau". */
  nouveau?: boolean;
  lien?: string;
  libelleLien?: string;
}

export interface GuideRole {
  intro: string;
  sections: SectionGuide[];
}

/**
 * Contenu du guide, propre à chaque rôle - cf. page Guide (un seul écran, le contenu affiché
 * dépend du rôle réellement connecté, cf. GuideComponent).
 */
/** Site vitrine : partagé par l'Administrateur et le Secrétariat (mêmes droits, cf. SecurityConfig). */
const SECTION_SITE_VITRINE: SectionGuide = {
  icone: 'globe',
  titre: 'Site vitrine',
  nouveau: true,
  description:
    "Votre établissement dispose d'un site web public, à présenter aux familles et futurs élèves. " +
    "Son adresse porte le nom de l'établissement (ex. …/#/vitrine/intec-sup) ; elle s'affiche en haut " +
    "de l'écran « Site vitrine », avec les boutons « Copier le lien » et « Voir mon site ».",
  etapes: [
    "Textes & couleurs : rendez le site visible au public, puis renseignez l'accroche, le titre, " +
      'le slogan, le texte de présentation, les horaires, vos réseaux sociaux et vos deux couleurs ' +
      '(aperçu en direct). Cliquez sur « Enregistrer » en bas du formulaire.',
    "Photos : ajoutez jusqu'à 8 grandes photos d'accueil (format paysage) qui défilent automatiquement " +
      'en haut du site — plusieurs à la fois, réordonnables avec les flèches. Ajoutez aussi les photos ' +
      '« Pourquoi nous choisir » et « Inscrivez-vous ». JPEG, PNG ou WebP, 6 Mo maximum.',
    "Formations et « Pourquoi nous choisir » : décrivez vos cursus (sans formation saisie, le site " +
      'affiche vos niveaux et filières) et vos points forts.',
    'Chiffres clés, Équipe de direction, Témoignages, Partenaires et Nos sites : chaque section ' +
      'du site public se remplit depuis son onglet, avec photo ou logo.',
    "Une section vide n'apparaît simplement pas sur le site : vous pouvez le compléter au fur et à mesure.",
  ],
  lien: '/ecole/vitrine',
  libelleLien: 'Personnaliser mon site',
};

/** Même travail pour la direction et le responsable pédagogique. */
const SECTION_EMPLOI_DU_TEMPS: SectionGuide = {
  icone: 'clock',
  titre: 'Emploi du temps',
  nouveau: true,
  description: "Préparez un projet, vérifiez-le, puis publiez-le à la date voulue. Personne ne voit le projet avant.",
  etapes: [
    "Réglez d'abord les heures de cours dans « Horaires », et les heures des vacataires dans « Disponibilités ».",
    "Dans « Préparer », commencez un projet et cliquez sur « Placer automatiquement ». Glissez ensuite les cours à la main pour corriger.",
    "« À vérifier » dit ce qui bloque et comment le régler. Cliquez sur « Publier » : enseignants et familles sont prévenus.",
    "Un enseignant est absent ? « Absences et remplacements » propose ceux qui sont libres à cette heure.",
  ],
  lien: '/ecole/emploi-du-temps',
  libelleLien: "Gérer l'emploi du temps",
};

export const GUIDE_PAR_ROLE: Record<Role, GuideRole> = {
  [Role.ADMINISTRATEUR]: {
    intro:
      "En tant qu'Administrateur, vous pilotez l'ensemble de l'établissement : paramétrage général, " +
      'gestion des droits, validation finale des inscriptions et supervision globale.',
    sections: [
      SECTION_SITE_VITRINE,
      {
        icone: 'calendar',
        titre: 'Années scolaires',
        description:
          "Créez l'année scolaire et activez-la : elle devient la référence pour les inscriptions, " +
          "l'emploi du temps et les bulletins. Le bouton « Copier » reprend les classes de l'an dernier, sans les élèves.",
        lien: '/ecole/annees-scolaires',
        libelleLien: 'Gérer les années scolaires',
      },
      {
        icone: 'grid',
        titre: 'Classes, niveaux, filières, matières',
        description: "Créez vos classes et voyez celles qui se remplissent : vous pouvez en dédoubler une et répartir les élèves équitablement.",
        lien: '/ecole/classes',
        libelleLien: 'Gérer les classes',
      },
      SECTION_EMPLOI_DU_TEMPS,
      {
        icone: 'file',
        titre: 'Documents',
        nouveau: true,
        description: 'Certificats, attestations, relevés de notes et listes de classe, avec un numéro et un QR code à scanner.',
        etapes: [
          "Dans « Modèles et signature », écrivez l'en-tête, la ville et le nom du signataire, puis ajoutez la signature et le cachet.",
          "Dans « Délivrer », cherchez l'élève, choisissez le document et imprimez-le. Une seconde impression porte la mention « Duplicata ».",
          "« Anciens élèves » retrouve un élève parti et télécharge tout son dossier.",
        ],
        lien: '/ecole/documents',
        libelleLien: 'Délivrer un document',
      },
      {
        icone: 'shield',
        titre: 'Comptes utilisateurs',
        description:
          'Créez les comptes du personnel. Chacun reçoit de quoi choisir son mot de passe : vous ne le ' +
          "connaissez jamais. Pour un remplaçant, indiquez son dernier jour d'accès.",
        lien: '/ecole/utilisateurs',
        libelleLien: 'Gérer les comptes',
      },
      {
        icone: 'sliders',
        titre: 'Rôles et droits',
        description:
          "Choisissez ce que chaque rôle peut voir et faire, et ouvrez ou fermez un droit pour une seule personne, avec une date de fin si besoin.",
        lien: '/ecole/droits',
        libelleLien: 'Régler les droits',
      },
      {
        icone: 'lock',
        titre: 'Sécurité',
        description:
          "Demandez un code du téléphone à la connexion pour les comptes sensibles, fermez une session ouverte et relisez le journal des actions.",
        lien: '/ecole/securite',
        libelleLien: 'Régler la sécurité',
      },
      {
        icone: 'clipboard',
        titre: 'Validation finale des inscriptions',
        description:
          "La file montre, pour chaque dossier, les pièces manquantes, un doublon possible, la place dans la classe et les frais. " +
          "Validez, accueillez provisoirement, demandez une correction ou refusez. La carte et le compte parent s'ouvrent à la validation.",
        etapes: [
          'Cochez plusieurs dossiers pour les valider ensemble : ceux qui demandent un regard restent dans la file.',
          'Dans les réglages, choisissez les pièces demandées, les rappels aux familles et la préinscription en ligne.',
        ],
        lien: '/ecole/inscriptions/a-valider',
        libelleLien: 'Voir la file',
      },
      {
        icone: 'flag',
        titre: "Décisions de fin d'année",
        description: 'Validez les décisions de passage, redoublement ou sortie proposées par la pédagogie.',
        lien: '/ecole/decisions-fin-annee',
        libelleLien: 'Voir les décisions',
      },
      {
        icone: 'dollar-sign',
        titre: 'Frais et caisse',
        description: "Fixez les frais, suivez les impayés, répondez aux demandes de réduction et d'annulation, et contrôlez les caisses.",
        lien: '/ecole/paiements-scolarite',
        libelleLien: 'Ouvrir les frais',
      },
      {
        icone: 'message-square',
        titre: 'Messages aux familles',
        description: "Envoyez une annonce, invitez les parents, suivez chaque message. Dans « Réglages » : le budget du mois, WhatsApp et les textes.",
        lien: '/ecole/messages',
        libelleLien: 'Écrire aux familles',
      },
      {
        icone: 'database',
        titre: 'Sauvegardes',
        description: 'Téléchargez une sauvegarde complète de la base, ou restaurez-en une précédente.',
        lien: '/ecole/sauvegardes',
        libelleLien: 'Voir les sauvegardes',
      },
    ],
  },

  [Role.SECRETARIAT]: {
    intro:
      'En tant que Secrétariat, vous gérez la vie scolaire au quotidien : saisie des inscriptions, ' +
      'constitution des dossiers, encaissements. La direction peut vous ouvrir d\'autres tâches.',
    sections: [
      {
        icone: 'sun',
        titre: 'Ma journée',
        description:
          "Votre accueil : inscrire, encaisser, et la liste de vos dossiers et de vos reçus du jour.",
        lien: '/dashboard/main',
        libelleLien: 'Voir ma journée',
      },
      SECTION_SITE_VITRINE,
      {
        icone: 'clipboard',
        titre: 'Inscriptions',
        description:
          "Saisissez les inscriptions et photographiez les pièces ; la direction valide ensuite. " +
          'Un dossier à corriger vous revient avec un message.',
        lien: '/ecole/inscriptions',
        libelleLien: 'Saisir une inscription',
      },
      {
        icone: 'users',
        titre: 'Élèves',
        description: 'Constituez et modifiez les dossiers élèves (identité, parents, photo, accord de la famille).',
        lien: '/ecole/eleves',
        libelleLien: 'Voir les élèves',
      },
      {
        icone: 'message-square',
        titre: 'Messages aux familles',
        description: "Envoyez une annonce, invitez les parents à un rendez-vous et corrigez les numéros qui ne répondent plus.",
        lien: '/ecole/messages',
        libelleLien: 'Écrire aux familles',
      },
      {
        icone: 'phone',
        titre: 'Tuteurs',
        description: "Un parent garde une seule fiche pour tous ses enfants : retrouvez-le par son nom ou son téléphone.",
        lien: '/ecole/tuteurs',
        libelleLien: 'Gérer les tuteurs',
      },
      {
        icone: 'credit-card',
        titre: 'Cartes élèves',
        description: "Éditez, dupliquez (carte perdue/abîmée) ou annulez une carte scolaire.",
        etapes: [
          "Le bouton « PDF » sous chaque carte produit un PDF identique à la carte affichée à l'écran, " +
            'prêt à imprimer ou à télécharger.',
          "L'onglet « Paramétrage » permet d'adapter la carte à votre établissement.",
        ],
        lien: '/ecole/cartes-eleves',
        libelleLien: 'Gérer les cartes',
      },
      {
        icone: 'dollar-sign',
        titre: 'Frais et caisse',
        description: 'Encaissez, remettez le reçu, et comptez votre caisse à la fin de la journée.',
        lien: '/ecole/paiements-scolarite',
        libelleLien: 'Ouvrir les frais',
      },
      {
        icone: 'log-out',
        titre: "Sorties d'élèves",
        description: "Enregistrez la sortie définitive d'un élève de l'établissement.",
        lien: '/ecole/sorties-eleves',
        libelleLien: 'Gérer les sorties',
      },
      {
        icone: 'file',
        titre: 'Pièces justificatives',
        description: "Déposez et classez les documents administratifs d'un dossier élève.",
        lien: '/ecole/eleves',
        libelleLien: 'Voir les élèves',
      },
    ],
  },

  [Role.RESPONSABLE_PEDAGOGIQUE]: {
    intro:
      "En tant que Responsable pédagogique, vous organisez l'enseignement : affectation des " +
      'enseignants, emploi du temps et gestion des salles.',
    sections: [
      {
        icone: 'user-check',
        titre: 'Affectations enseignants',
        description: "Affectez chaque enseignant à ses classes et matières pour l'année active.",
        lien: '/ecole/affectations-enseignants',
        libelleLien: 'Gérer les affectations',
      },
      SECTION_EMPLOI_DU_TEMPS,
      {
        icone: 'map-pin',
        titre: 'Salles',
        description: "Gérez les salles disponibles pour l'affectation des cours.",
        lien: '/ecole/salles',
        libelleLien: 'Gérer les salles',
      },
      {
        icone: 'flag',
        titre: "Décisions de fin d'année",
        description: 'Proposez les décisions de passage, redoublement ou sortie pour validation par la direction.',
        lien: '/ecole/decisions-fin-annee',
        libelleLien: 'Gérer les décisions',
      },
      {
        icone: 'edit-3',
        titre: 'Dérogations de notes',
        description:
          "Accordez une dérogation exceptionnelle de date limite de saisie pour une évaluation précise.",
        lien: '/ecole/evaluations',
        libelleLien: 'Voir les évaluations',
      },
    ],
  },

  [Role.SURVEILLANCE]: {
    intro: "En tant que Surveillant(e), vous suivez les présences et la discipline des élèves.",
    sections: [
      {
        icone: 'check-square',
        titre: 'Appel',
        description:
          "Faites l'appel d'une classe, ou recopiez une feuille papier. La page marche aussi sans internet : l'appel part quand la connexion revient.",
        lien: '/ecole/appel',
        libelleLien: "Faire l'appel",
      },
      {
        icone: 'calendar',
        titre: 'Absences et discipline',
        description:
          "Suivez les appels et les absents du jour. Dans « À traiter », répondez aux justificatifs des familles, validez les messages en attente et préparez les lettres.",
        lien: '/ecole/absences',
        libelleLien: 'Voir les absences',
      },
      {
        icone: 'message-square',
        titre: 'Messages aux familles',
        description: "Convoquez un parent, suivez sa réponse et vérifiez que les messages sont arrivés.",
        lien: '/ecole/messages',
        libelleLien: 'Écrire aux familles',
      },
      {
        icone: 'users',
        titre: 'Élèves',
        description:
          "Retrouvez un élève et le téléphone de ses parents.",
        lien: '/ecole/eleves',
        libelleLien: 'Voir les élèves',
      },
      {
        icone: 'clock',
        titre: 'Emploi du temps',
        description:
          "Voyez les cours du jour et les enseignants à remplacer.",
        lien: '/ecole/emploi-du-temps',
        libelleLien: "Voir l'emploi du temps",
      },
    ],
  },

  [Role.ECONOME]: {
    intro: "En tant qu'Économe, vous tenez les frais, les encaissements et les dépenses de l'école.",
    sections: [
      {
        icone: 'sun',
        titre: 'Ma journée',
        description:
          "Votre accueil : encaisser, et la liste de vos reçus du jour avec leur total.",
        lien: '/dashboard/main',
        libelleLien: 'Voir ma journée',
      },
      {
        icone: 'dollar-sign',
        titre: 'Frais et caisse',
        description:
          "Encaissez, remettez le reçu, comptez votre caisse, suivez les retards et fixez les frais. Un reçu ne se supprime pas : son annulation passe par la direction.",
        lien: '/ecole/paiements-scolarite',
        libelleLien: 'Ouvrir les frais',
      },
      {
        icone: 'credit-card',
        titre: 'Dépenses',
        description:
          "Notez chaque dépense de l'école avec sa date et son motif.",
        lien: '/ecole/depenses',
        libelleLien: 'Gérer les dépenses',
      },
    ],
  },

  [Role.ENSEIGNANT]: {
    intro:
      'En tant qu\'Enseignant, vous suivez vos classes au quotidien : emploi du temps, appel, ' +
      'évaluations, notes, cours et devoirs.',
    sections: [
      {
        icone: 'clock',
        titre: 'Mon emploi du temps',
        description: 'Consultez vos créneaux de cours de la semaine.',
        lien: '/espace-enseignant/emploi-du-temps',
        libelleLien: 'Voir mon emploi du temps',
      },
      {
        icone: 'check-square',
        titre: 'Appel',
        description: 'Tous les élèves sont présents au départ : touchez seulement les absents et les retards. Cela marche aussi sans internet, l\'appel part quand la connexion revient.',
        lien: '/ecole/appel',
        libelleLien: "Faire l'appel",
      },
      {
        icone: 'edit-3',
        titre: 'Évaluations',
        description: 'Créez vos évaluations (devoirs, compositions, examens) pour vos classes affectées.',
        lien: '/ecole/evaluations',
        libelleLien: 'Gérer mes évaluations',
      },
      {
        icone: 'check-square',
        titre: 'Saisie des notes',
        description: "Saisissez les notes de vos élèves avant la date limite de la période.",
        lien: '/ecole/notes',
        libelleLien: 'Saisir des notes',
      },
      {
        icone: 'folder',
        titre: 'Mes cours',
        description: 'Déposez vos supports de cours (chapitres, documents) pour vos élèves.',
        lien: '/espace-enseignant/mes-cours',
        libelleLien: 'Gérer mes cours',
      },
      {
        icone: 'edit-3',
        titre: 'Devoirs',
        description: 'Donnez des devoirs à vos élèves et corrigez leurs réponses déposées.',
        lien: '/espace-enseignant/devoirs',
        libelleLien: 'Gérer les devoirs',
      },
    ],
  },

  [Role.ELEVE]: {
    intro: 'Bienvenue dans votre espace élève : consultez votre dossier, votre emploi du temps et vos résultats.',
    sections: [
      {
        icone: 'user',
        titre: 'Mon dossier',
        description: "Consultez vos informations d'inscription.",
        lien: '/espace-eleve/dossier',
        libelleLien: 'Voir mon dossier',
      },
      {
        icone: 'clock',
        titre: 'Emploi du temps',
        description: 'Consultez l\'emploi du temps de votre classe.',
        lien: '/espace-eleve/emploi-du-temps',
        libelleLien: "Voir l'emploi du temps",
      },
      {
        icone: 'calendar',
        titre: 'Absences',
        description: 'Consultez l\'historique de vos absences et retards.',
        lien: '/espace-eleve/absences',
        libelleLien: 'Voir mes absences',
      },
      {
        icone: 'file-text',
        titre: 'Bulletins',
        description: 'Téléchargez vos bulletins déjà publiés.',
        lien: '/espace-eleve/bulletins',
        libelleLien: 'Voir mes bulletins',
      },
      {
        icone: 'book-open',
        titre: 'Mes cours',
        description: 'Accédez aux supports de cours déposés par vos enseignants.',
        lien: '/espace-eleve/cours',
        libelleLien: 'Voir mes cours',
      },
      {
        icone: 'edit-3',
        titre: 'Devoirs',
        description: 'Consultez les devoirs donnés et déposez vos réponses.',
        lien: '/espace-eleve/devoirs',
        libelleLien: 'Voir mes devoirs',
      },
    ],
  },

  [Role.BIBLIOTHECAIRE]: {
    intro: 'En tant que Bibliothécaire, vous tenez le catalogue, les prêts et les retours de votre université.',
    sections: [
      {
        icone: 'book',
        titre: 'Catalogue',
        description: 'Ajoutez les livres et leurs exemplaires, et donnez une cote aux mémoires remis à la bibliothèque.',
        lien: '/universite/bibliotheque',
        libelleLien: 'Ouvrir le catalogue',
      },
      {
        icone: 'repeat',
        titre: 'Prêts et retours',
        description: "Prêtez, prolongez et rendez un livre avec son code et le matricule du lecteur. Les retards s'y affichent.",
        lien: '/universite/prets',
        libelleLien: 'Voir les prêts',
      },
      {
        icone: 'sliders',
        titre: 'Règles de prêt',
        description: 'Fixez le nombre de livres, la durée des prêts, les réservations et les rappels.',
        lien: '/universite/reglages-bibliotheque',
        libelleLien: 'Régler les prêts',
      },
    ],
  },

  [Role.PARENT]: {
    intro: 'Bienvenue dans votre espace parent : suivez la scolarité de votre enfant.',
    sections: [
      {
        icone: 'user',
        titre: 'Dossier',
        description: "Consultez le dossier d'inscription de votre enfant.",
        lien: '/espace-eleve/dossier',
        libelleLien: 'Voir le dossier',
      },
      {
        icone: 'clock',
        titre: 'Emploi du temps',
        description: 'Consultez l\'emploi du temps de la classe de votre enfant.',
        lien: '/espace-eleve/emploi-du-temps',
        libelleLien: "Voir l'emploi du temps",
      },
      {
        icone: 'calendar',
        titre: 'Absences',
        description: 'Consultez les absences et les retards de votre enfant, et expliquez une absence avec une photo du mot ou du certificat.',
        lien: '/espace-eleve/absences',
        libelleLien: 'Voir les absences',
      },
      {
        icone: 'file-text',
        titre: 'Bulletins',
        description: "Ouvrez le bulletin de votre enfant, dites à l'école que vous l'avez reçu, et demandez un rendez-vous si besoin.",
        lien: '/espace-eleve/bulletins',
        libelleLien: 'Voir les bulletins',
      },
      {
        icone: 'credit-card',
        titre: 'Frais de scolarité',
        description: 'Voyez ce qui reste à payer, les dates, et tous vos reçus.',
        lien: '/espace-eleve/frais',
        libelleLien: 'Voir les frais',
      },
      {
        icone: 'message-square',
        titre: 'Messages et rendez-vous',
        description: "Relisez les messages de l'école, confirmez un rendez-vous ou demandez-en un.",
        lien: '/espace-eleve/messages',
        libelleLien: 'Voir les messages',
      },
    ],
  },

  [Role.SUPER_ADMIN]: {
    intro:
      'En tant que Super administrateur, vous pilotez la plateforme : établissements, sauvegardes et ' +
      'audit, tous établissements confondus.',
    sections: [
      {
        icone: 'bar-chart-2',
        titre: 'Tableau de bord',
        description:
          'Visualisez les agrégats tous établissements confondus : comptes, élèves, paiements, ' +
          'connexions échouées.',
        lien: '/plateforme/dashboard',
        libelleLien: 'Voir le tableau de bord',
      },
      {
        icone: 'briefcase',
        titre: 'Établissements',
        description:
          'Inscrivez un nouvel établissement avec son premier compte administrateur, activez ou ' +
          'désactivez un établissement existant.',
        lien: '/plateforme/etablissements',
        libelleLien: 'Gérer les établissements',
      },
      {
        icone: 'database',
        titre: 'Sauvegardes',
        description: 'Téléchargez ou restaurez une sauvegarde complète de la base partagée.',
        lien: '/ecole/sauvegardes',
        libelleLien: 'Voir les sauvegardes',
      },
      {
        icone: 'activity',
        titre: 'Audit',
        description: 'Consultez l\'activité de tous les établissements : actions, connexions, sécurité.',
        lien: '/plateforme/audit',
        libelleLien: "Voir l'audit",
      },
    ],
  },
};
