package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.EtatRemise;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.regles.Moyennes;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Du calcul à la publication (NOT-06 à NOT-09). Un bulletin publié n'est jamais modifié : on publie une version corrigée. */
@Service
@RequiredArgsConstructor
@Transactional
public class BulletinsService {

    private final BulletinRepository repository;
    private final BulletinMatiereRepository ligneRepository;
    private final ClasseRepository classeRepository;
    private final PeriodeRepository periodeRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final PreparationBulletins preparation;
    private final CalculBulletins calcul;
    private final VerificationNotes verification;
    private final ImpressionBulletins impression;
    private final RemiseBulletins remise;
    private final ReglesCycleResolver reglesCycle;
    private final SecurityService securite;
    private final AuteurCourant auteur;

    // --- Lecture ---

    @Transactional(readOnly = true)
    public List<AvancementDto> avancement(UUID periodeId) {
        Periode periode = periode(periodeId);
        Set<UUID> miennes = securite.limiteASesCours() ? sesClasses(periode.getAnneeScolaire().getId()) : null;
        return verification.avancement(periode, classeRepository.findByAnneeScolaireIdAndEtablissementId(periode.getAnneeScolaire().getId(), TenantContext.get()).stream()
                .filter(c -> miennes == null || miennes.contains(c.getId())).toList(), direction());
    }

    @Transactional(readOnly = true)
    public ClasseBulletinsDto classe(UUID classeId, UUID periodeId) {
        Classe classe = classe(classeId);
        Periode periode = periode(classe, periodeId);
        // Toutes les versions sont lues ; seule la dernière de chaque élève est montrée.
        Map<UUID, Bulletin> derniers = new LinkedHashMap<>();
        repository.deLaClasse(classeId, periodeId, TenantContext.get()).forEach(b -> derniers.putIfAbsent(b.getEleve().getId(), b));
        Map<UUID, Integer> sansNote = new HashMap<>();
        if (!derniers.isEmpty()) {
            ligneRepository.findByBulletinIdIn(derniers.values().stream().map(Bulletin::getId).toList()).stream().filter(l -> l.getMoyenneMatiere() == null).forEach(l -> sansNote.merge(l.getBulletin().getId(), 1, Integer::sum));
        }
        boolean direction = direction();
        Bulletin un = derniers.values().stream().max(Comparator.comparing(Bulletin::getDateGeneration)).orElse(null);
        return new ClasseBulletinsDto(classe.getNom(), periode.getLibelle(), matieres(classe), bareme(classe), (int) calcul.eleves(classe).stream().filter(i -> !derniers.containsKey(i.getEleve().getId())).count(), un == null ? null : un.getMoyenneClasse(),
                un == null ? null : un.getMoyenneMax(), un == null ? null : un.getMoyenneMin(), conseil(classe), verification.anomalies(classe, periode),
                derniers.values().stream().map(b -> resume(b, sansNote.getOrDefault(b.getId(), 0), direction)).toList());
    }

    /** Tous les bulletins d'un élève, avec leurs versions (NOT-09). */
    @Transactional(readOnly = true)
    public List<HistoriqueBulletinDto> historique(UUID eleveId) {
        if (!securite.enseignantAffecteAEleve(eleveId)) {
            throw new AccessDeniedException("Cet élève n'est pas dans vos classes.");
        }
        boolean direction = direction();
        return repository.historique(eleveId, TenantContext.get()).stream().map(b -> new HistoriqueBulletinDto(b.getPeriode().getId(), b.getPeriode().getLibelle(), b.getPeriode().getAnneeScolaire().getLibelle(), b.getClasse().getNom(),
                bareme(b.getClasse()), resume(b, 0, direction))).toList();
    }

    @Transactional(readOnly = true)
    public List<LigneBulletinDto> lignes(UUID id) {
        Bulletin b = bulletin(id);
        verifierClasse(b.getClasse());
        return ligneRepository.findByBulletinId(id).stream().sorted(ImpressionBulletins.ORDRE).map(l -> new LigneBulletinDto(l.getId(), l.getMatiere().getId(), l.getMatiere().getLibelle(), l.getEnseignant(),
                Moyennes.affichee(l.getNoteClasse()), Moyennes.affichee(l.getNoteComposition()), Moyennes.affichee(l.getMoyenneMatiere()), l.getCoefficient(), Moyennes.affichee(l.getTotalPoints()), l.getRang(),
                l.getAppreciationMatiere())).toList();
    }

    private static BulletinResumeDto resume(Bulletin b, int sansNote, boolean direction) {
        return new BulletinResumeDto(b.getId(), b.getEleve().getId(), b.getEleve().getMatricule(), b.getEleve().getPrenom() + " " + b.getEleve().getNom(), b.getMoyenneGenerale(), b.getRang(), b.isExAequo(),
                b.getDecisionConseil(), b.isMentionChoisie(), b.getAppreciationGenerale(), b.getNoteConduite(), b.getHeuresAbsence(), b.getNombreRetards(), b.getMoyenneAnnuelle(), b.getStatut(), b.getVersion(), b.getPublieLe(),
                sansNote, direction ? b.getEtatRemise() : null, direction ? b.getMontantDu() : null);
    }

    // --- Calcul et contrôle ---

    public int calculer(UUID classeId, UUID periodeId) {
        Classe classe = classe(classeId);
        securite.verifierProfesseurPrincipal(classe);
        Periode periode = periode(classe, periodeId);
        if (calcul.eleves(classe).isEmpty()) {
            throw new RegleGestionException("Cette classe n'a pas encore d'élève.");
        }
        int calcules = preparation.preparer(classe, periode, List.of(), false).size();
        auteur.tracer("CALCUL_BULLETINS", "Classe", classeId, null, classe.getNom() + ", " + periode.getLibelle() + " : " + calcules);
        return calcules;
    }

    /** La nuit : seulement ceux qui n'existent pas encore, pour ne pas défaire un contrôle. Avant la fin de la période, il faut que toutes les notes soient là. */
    public int completer(UUID classeId, UUID periodeId, boolean finie) {
        Classe classe = trouver(classeId);
        Periode periode = periode(classe, periodeId);
        boolean prete = finie || verification.anomalies(classe, periode).stream().allMatch(a -> a.type().equals("ECART"));
        return prete ? preparation.preparer(classe, periode, List.of(), true).size() : 0;
    }

    public List<UUID> classesDuNiveau(UUID niveauId, UUID periodeId) {
        return classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(niveauId, periode(periodeId).getAnneeScolaire().getId(), TenantContext.get()).stream().map(Classe::getId).toList();
    }

    public String nomDeClasse(UUID classeId) {
        return trouver(classeId).getNom();
    }

    /** Les notes et les appréciations ont été relues : plus rien ne change sans refaire le calcul. */
    public int controler(UUID classeId, UUID periodeId) {
        Classe classe = classe(classeId);
        periode(classe, periodeId);
        List<Bulletin> brouillons = repository.deLaClasse(classeId, periodeId, TenantContext.get()).stream().filter(b -> b.getStatut() == StatutBulletin.BROUILLON).toList();
        if (brouillons.isEmpty()) {
            throw new RegleGestionException("Il n'y a pas de bulletin à contrôler. Calculez-les d'abord.");
        }
        brouillons.forEach(b -> b.setStatut(StatutBulletin.CONTROLE));
        auteur.tracer("CONTROLE_BULLETINS", "Classe", classeId, null, classe.getNom() + " : " + brouillons.size());
        return brouillons.size();
    }

    // --- Appréciations et conseil de classe ---

    @Transactional(readOnly = true)
    public List<AppreciationDto> appreciations(UUID classeId, UUID periodeId, UUID matiereId) {
        Classe classe = classe(classeId);
        securite.verifierEnseignantAffecte(classeId, matiereId);
        periode(classe, periodeId);
        Map<UUID, Bulletin> derniers = new LinkedHashMap<>();
        repository.deLaClasse(classeId, periodeId, TenantContext.get()).forEach(b -> derniers.putIfAbsent(b.getEleve().getId(), b));
        if (derniers.isEmpty()) {
            return List.of();
        }
        Map<UUID, BulletinMatiere> lignes = ligneRepository.findByBulletinIdIn(derniers.values().stream().map(Bulletin::getId).toList()).stream().filter(l -> l.getMatiere().getId().equals(matiereId))
                .collect(Collectors.toMap(l -> l.getBulletin().getId(), l -> l, (a, b) -> a));
        return derniers.values().stream().filter(b -> lignes.containsKey(b.getId())).map(b -> {
            BulletinMatiere l = lignes.get(b.getId());
            return new AppreciationDto(l.getId(), b.getEleve().getId(), b.getEleve().getPrenom() + " " + b.getEleve().getNom(), Moyennes.affichee(l.getMoyenneMatiere()), l.getAppreciationMatiere(), b.getStatut() == StatutBulletin.BROUILLON);
        }).toList();
    }

    public void ecrireAppreciations(AppreciationsSaisieDto dto) {
        Map<UUID, String> textes = new HashMap<>();
        dto.appreciations().forEach(a -> textes.put(a.ligneId(), net(a.texte())));
        List<BulletinMatiere> lignes = ligneRepository.findByIdIn(textes.keySet());
        if (lignes.size() != textes.size()) {
            throw new RegleGestionException("Ces bulletins ont été recalculés entre-temps. Rechargez la page.");
        }
        Set<String> verifies = new HashSet<>();
        for (BulletinMatiere l : lignes) {
            UUID classe = l.getBulletin().getClasse().getId(), matiere = l.getMatiere().getId();
            if (verifies.add(classe + "/" + matiere)) {
                securite.verifierEnseignantAffecte(classe, matiere);
            }
            verifierBrouillon(l.getBulletin());
            l.setAppreciationMatiere(textes.get(l.getId()));
        }
    }

    public void ecrireConseil(UUID id, ConseilDto dto) {
        Bulletin b = bulletin(id);
        securite.verifierProfesseurPrincipal(b.getClasse());
        verifierBrouillon(b);
        b.setAppreciationGenerale(net(dto.appreciation()));
        String mention = net(dto.mention());
        b.setMentionChoisie(mention != null);
        b.setDecisionConseil(mention == null ? preparation.mention(b.getMoyenneGenerale(), b.getClasse()) : mention.equals("AUCUNE") ? null : mention);
    }

    private static void verifierBrouillon(Bulletin b) {
        if (b.getStatut() == StatutBulletin.CONTROLE) {
            throw new RegleGestionException("Le bulletin de " + b.getEleve().getPrenom() + " est déjà contrôlé. Refaites le calcul de la classe pour le rouvrir.");
        }
        if (b.getStatut() != StatutBulletin.BROUILLON) {
            throw new RegleGestionException("Le bulletin de " + b.getEleve().getPrenom() + " est déjà publié. La direction peut préparer une version corrigée.");
        }
    }

    // --- Publication ---

    public PublicationFaiteDto publier(PublicationDto dto) {
        Classe classe = classe(dto.classeId());
        Periode periode = periode(classe, dto.periodeId());
        Set<UUID> choisis = dto.eleves() == null ? Set.of() : new HashSet<>(dto.eleves());
        // Le dernier calcul, avec les notes de maintenant : ce qui est publié est toujours juste.
        List<Bulletin> prets = preparation.preparer(classe, periode, choisis, false).stream().filter(b -> b.getMoyenneGenerale() != null).toList();
        if (prets.isEmpty()) {
            throw new RegleGestionException("Aucun bulletin à publier : ils le sont déjà, ou les élèves n'ont pas de note.");
        }
        Map<UUID, List<String>> manques = new HashMap<>();
        ligneRepository.findByBulletinIdIn(prets.stream().map(Bulletin::getId).toList()).stream().filter(l -> l.getMoyenneMatiere() == null)
                .forEach(l -> manques.computeIfAbsent(l.getBulletin().getId(), x -> new ArrayList<>()).add(l.getMatiere().getLibelle()));
        String motif = net(dto.motif());
        if (!manques.isEmpty() && motif == null) {
            Set<String> matieres = new TreeSet<>();
            manques.values().forEach(matieres::addAll);
            throw new RegleGestionException("Des matières n'ont pas de note (" + String.join(", ", matieres) + ") pour " + manques.size() + (manques.size() > 1 ? " élèves" : " élève") + ". Complétez-les, ou écrivez pourquoi vous publiez quand même.");
        }
        Utilisateur moi = auteur.utilisateur();
        LocalDateTime maintenant = LocalDateTime.now();
        Map<UUID, Bulletin> remplaces = new HashMap<>();
        for (Bulletin b : prets) {
            if (b.getVersion() > 1) {
                repository.publie(b.getEleve().getId(), periode.getId()).ifPresent(ancien -> {
                    ancien.setStatut(StatutBulletin.REMPLACE);
                    remplaces.put(b.getId(), ancien);
                });
            }
        }
        // L'ancienne version laisse sa place avant que la nouvelle la prenne.
        repository.flush();
        for (Bulletin b : prets) {
            b.setStatut(StatutBulletin.PUBLIE);
            b.setPubliePar(moi);
            b.setPublieLe(maintenant);
            b.setMotifIncomplet(manques.containsKey(b.getId()) ? motif : null);
            b.setCodeVerification(UUID.randomUUID().toString().replace("-", ""));
            b.setContenu(impression.figer(b));
            auteur.tracer("PUBLICATION_BULLETIN", "Bulletin", b.getId(), null, b.getEleve().getPrenom() + " " + b.getEleve().getNom() + ", " + periode.getLibelle() + (b.getVersion() > 1 ? ", version " + b.getVersion() : "")
                    + (b.getMotifIncomplet() == null ? "" : ". Matières sans note : " + motif));
        }
        return remise.remettre(prets, remplaces);
    }

    /** Prépare la correction d'un bulletin publié ; l'ancien reste valable jusqu'à la publication du nouveau. */
    public UUID nouvelleVersion(UUID id) {
        Bulletin ancien = bulletin(id);
        if (ancien.getStatut() != StatutBulletin.PUBLIE) {
            throw new RegleGestionException("Seul un bulletin publié se corrige par une nouvelle version.");
        }
        UUID eleve = ancien.getEleve().getId();
        if (repository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve, ancien.getPeriode().getId()).filter(b -> b.getVersion() > ancien.getVersion()).isPresent()) {
            throw new RegleGestionException("Une version corrigée est déjà en préparation pour cet élève.");
        }
        Bulletin nouveau = repository.saveAndFlush(Bulletin.builder().eleve(ancien.getEleve()).classe(ancien.getClasse()).periode(ancien.getPeriode()).version(ancien.getVersion() + 1).statut(StatutBulletin.BROUILLON)
                .dateGeneration(LocalDateTime.now()).appreciationGenerale(ancien.getAppreciationGenerale()).decisionConseil(ancien.getDecisionConseil()).mentionChoisie(ancien.isMentionChoisie()).build());
        ligneRepository.findByBulletinId(id).forEach(l -> ligneRepository.save(BulletinMatiere.builder().bulletin(nouveau).matiere(l.getMatiere()).coefficient(l.getCoefficient()).moyenneMatiere(l.getMoyenneMatiere())
                .noteClasse(l.getNoteClasse()).noteComposition(l.getNoteComposition()).totalPoints(l.getTotalPoints()).appreciationMatiere(l.getAppreciationMatiere()).build()));
        ligneRepository.flush();
        if (preparation.preparer(ancien.getClasse(), ancien.getPeriode(), List.of(eleve), false).isEmpty()) {
            throw new RegleGestionException("Cet élève n'est plus dans la classe " + ancien.getClasse().getNom() + ".");
        }
        auteur.tracer("CORRECTION_BULLETIN", "Bulletin", nouveau.getId(), "version " + ancien.getVersion(), "version " + nouveau.getVersion() + " en préparation");
        return nouveau.getId();
    }

    public void supprimer(UUID id) {
        Bulletin b = bulletin(id);
        if (b.getStatut() == StatutBulletin.PUBLIE || b.getStatut() == StatutBulletin.REMPLACE) {
            throw new RegleGestionException("Un bulletin publié ne se supprime pas. Préparez une version corrigée.");
        }
        repository.delete(b);
        auteur.tracer("SUPPRESSION_BULLETIN", "Bulletin", id, b.getEleve().getPrenom() + " " + b.getEleve().getNom() + ", " + b.getPeriode().getLibelle(), null);
    }

    // --- Impression ---

    public byte[] pdf(UUID id) {
        Bulletin b = bulletin(id);
        verifierClasse(b.getClasse());
        return impression.imprimer(List.of(b), lecteur());
    }

    /** Toute la classe en un fichier. Les bulletins retenus n'y sont pas ; à défaut de bulletin publié, ce sont les projets. */
    public byte[] lot(UUID classeId, UUID periodeId, List<UUID> eleves) {
        Classe classe = classe(classeId);
        periode(classe, periodeId);
        List<Bulletin> tous = repository.deLaClasse(classeId, periodeId, TenantContext.get()).stream().filter(b -> eleves == null || eleves.isEmpty() || eleves.contains(b.getEleve().getId())).toList();
        List<Bulletin> publies = tous.stream().filter(b -> b.getStatut() == StatutBulletin.PUBLIE).toList();
        ImpressionBulletins.Lecteur lecteur = lecteur();
        List<Bulletin> choisis = (publies.isEmpty() ? tous.stream().filter(b -> b.getStatut() != StatutBulletin.REMPLACE) : publies.stream())
                .filter(b -> lecteur != ImpressionBulletins.Lecteur.DIRECTION || b.getEtatRemise() != EtatRemise.RETENU).toList();
        if (choisis.isEmpty()) {
            throw new RegleGestionException(publies.isEmpty() ? "Il n'y a pas encore de bulletin pour cette classe." : "Tous ces bulletins sont retenus pour impayé.");
        }
        return impression.imprimer(choisis, lecteur);
    }

    private ImpressionBulletins.Lecteur lecteur() {
        return direction() ? ImpressionBulletins.Lecteur.DIRECTION : ImpressionBulletins.Lecteur.PERSONNEL;
    }

    // --- Réglages ---

    @Transactional(readOnly = true)
    public ReglagesBulletinDto reglages() {
        ReglageBulletin r = reglageRepository.de(TenantContext.get());
        return new ReglagesBulletinDto(r.isZeroAbsenceNonJustifiee(), r.getEcartInhabituel(), r.isRelancesEnseignants(), r.getSeuilTableauHonneur(), r.isAfficherRangMatiere(), r.isRetenueImpayes(), r.getLienJours());
    }

    public ReglagesBulletinDto regler(ReglagesBulletinDto dto) {
        String avant = reglages().toString();
        reglageRepository.save(new ReglageBulletin(TenantContext.get(), dto.zeroAbsenceNonJustifiee(), dto.ecartInhabituel(), dto.relancesEnseignants(), dto.seuilTableauHonneur(), dto.afficherRangMatiere(),
                dto.retenueImpayes(), dto.lienJours()));
        auteur.tracer("REGLAGE_BULLETINS", "Etablissement", TenantContext.get(), avant, dto.toString());
        return dto;
    }

    // --- Contrôles ---

    Bulletin bulletin(UUID id) {
        Bulletin b = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bulletin", id));
        securite.verifierMemeEtablissement(b.getEtablissementId());
        return b;
    }

    private Classe classe(UUID id) {
        Classe classe = trouver(id);
        verifierClasse(classe);
        return classe;
    }

    private Classe trouver(UUID id) {
        Classe classe = classeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Classe", id));
        securite.verifierMemeEtablissement(classe.getEtablissementId());
        return classe;
    }

    /** Un enseignant n'ouvre que ses classes. */
    private void verifierClasse(Classe classe) {
        if (securite.limiteASesCours() && !sesClasses(classe.getAnneeScolaire().getId()).contains(classe.getId())) {
            throw new AccessDeniedException("Vous n'enseignez pas dans cette classe.");
        }
    }

    private Set<UUID> sesClasses(UUID anneeId) {
        return enseignantRepository.findByUtilisateurId(auteur.id()).map(e -> {
            Set<UUID> ids = affectationRepository.findByEnseignantIdAndAnneeScolaireId(e.getId(), anneeId).stream().map(a -> a.getClasse().getId()).collect(Collectors.toSet());
            classeRepository.findByProfesseurPrincipalId(e.getId()).forEach(c -> ids.add(c.getId()));
            return ids;
        }).orElse(Set.of());
    }

    private Periode periode(UUID id) {
        Periode periode = periodeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Période", id));
        securite.verifierMemeEtablissement(periode.getEtablissementId());
        return periode;
    }

    private Periode periode(Classe classe, UUID id) {
        Periode periode = periode(id);
        if (!periode.getAnneeScolaire().getId().equals(classe.getAnneeScolaire().getId())) {
            throw new RegleGestionException("Cette période n'est pas de la même année que la classe.");
        }
        return periode;
    }

    private List<MatiereChoixDto> matieres(Classe classe) {
        Set<UUID> miennes = !securite.limiteASesCours() ? null : enseignantRepository.findByUtilisateurId(auteur.id()).map(e -> affectationRepository.findByEnseignantIdAndAnneeScolaireId(e.getId(), classe.getAnneeScolaire().getId()).stream()
                .filter(a -> a.getClasse().getId().equals(classe.getId())).map(a -> a.getMatiere().getId()).collect(Collectors.toSet())).orElse(Set.of());
        return calcul.programme(classe).stream().map(MatiereNiveau::getMatiere).filter(m -> miennes == null || miennes.contains(m.getId())).map(m -> new MatiereChoixDto(m.getId(), m.getLibelle())).toList();
    }

    private boolean conseil(Classe classe) {
        try {
            securite.verifierProfesseurPrincipal(classe);
            return true;
        } catch (AccessDeniedException e) {
            return false;
        }
    }

    private int bareme(Classe classe) {
        return reglesCycle.pour(classe).bareme().echelleMoyenne().intValue();
    }

    private boolean direction() {
        Utilisateur moi = auteur.utilisateur();
        return moi != null && moi.getRole() == Role.ADMINISTRATEUR;
    }

    private static String net(String texte) {
        return texte == null || texte.isBlank() ? null : texte.strip();
    }
}
