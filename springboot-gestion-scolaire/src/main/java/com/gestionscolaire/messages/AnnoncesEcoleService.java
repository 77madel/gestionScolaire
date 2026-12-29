package com.gestionscolaire.messages;

import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.exception.*;
import com.gestionscolaire.messages.MessagesFamilles.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Annonces à toute l'école, un cycle, un niveau, une classe ou au personnel (COM-02). */
@Service
@RequiredArgsConstructor
@Transactional
public class AnnoncesEcoleService {

    /** Au-delà, l'envoi se confirme après avoir vu le nombre de messages et le coût. */
    static final int SANS_CONFIRMATION = 50;
    private static final Set<Role> FAMILLES = EnumSet.of(Role.PARENT, Role.ELEVE, Role.SUPER_ADMIN);
    private static final String LIEN_PARENT = "/espace-eleve/messages";

    private final AnnonceRepository repository;
    private final MessageFamilleRepository messageRepository;
    private final TuteurRepository tuteurRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ClasseRepository classeRepository;
    private final NiveauRepository niveauRepository;
    private final EtablissementRepository etablissementRepository;
    private final MessagesFamilles messages;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public EstimationDto estimer(AnnonceSaisieDto dto) {
        Ecole ecole = messages.ecole();
        return dto.portee() == PorteeAnnonce.PERSONNEL ? new EstimationDto(personnel().size(), personnel().size(), Map.of(), 0, BigDecimal.ZERO, reste(ecole), false)
                : estimer(ecole, familles(dto), TypeMessageFamille.ANNONCE, valeurs(dto));
    }

    EstimationDto estimer(Ecole ecole, List<Tuteur> parents, TypeMessageFamille type, Map<String, String> valeurs) {
        String contenu = MessagesFamilles.texte(ecole, type, valeurs);
        Map<CanalMessageFamille, Integer> canaux = new EnumMap<>(CanalMessageFamille.class);
        BigDecimal cout = BigDecimal.ZERO;
        int application = 0, sansMoyen = 0;
        for (Tuteur t : parents) {
            boolean compte = t.getUtilisateur() != null && Boolean.TRUE.equals(t.getUtilisateur().getStatutActif());
            application += compte ? 1 : 0;
            Chemin chemin = messages.chemin(ecole, t, type, contenu, valeurs);
            if (chemin.canal() == null) {
                sansMoyen += compte ? 0 : 1;
            } else {
                canaux.merge(chemin.canal(), 1, Integer::sum);
                cout = cout.add(chemin.cout());
            }
        }
        return new EstimationDto(parents.size(), application, canaux, sansMoyen, cout, reste(ecole), parents.size() > SANS_CONFIRMATION);
    }

    private BigDecimal reste(Ecole ecole) {
        Integer plafond = ecole.reglage().getPlafond();
        return plafond == null ? null : BigDecimal.valueOf(plafond).subtract(messageRepository.depense(TenantContext.get(), LocalDate.now().withDayOfMonth(1).atStartOfDay())).max(BigDecimal.ZERO);
    }

    public AnnonceEcoleDto envoyer(AnnonceSaisieDto dto) {
        Ecole ecole = messages.ecole();
        boolean interne = dto.portee() == PorteeAnnonce.PERSONNEL;
        List<Utilisateur> personnel = interne ? personnel() : List.of();
        List<Tuteur> parents = interne ? List.of() : familles(dto);
        EstimationDto estimation = estimer(ecole, parents, TypeMessageFamille.ANNONCE, valeurs(dto));
        confirmer(estimation, dto.confirme());
        if (parents.isEmpty() && personnel.isEmpty()) {
            throw new RegleGestionException("Personne ne recevrait cette annonce : aucun parent n'est enregistré pour ces élèves.");
        }
        Annonce a = repository.save(Annonce.builder().expediteur(auteur.utilisateur()).portee(dto.portee()).classe(dto.portee() == PorteeAnnonce.CLASSE ? classe(dto.cibleId()) : null)
                .niveau(dto.portee() == PorteeAnnonce.NIVEAU ? niveau(dto.cibleId()) : null).cycle(dto.portee() == PorteeAnnonce.CYCLE ? dto.cycle() : null).titre(dto.titre().trim()).message(dto.message().trim())
                .dateEnvoi(LocalDateTime.now()).nombreDestinataires(parents.size() + personnel.size()).coutEstime(estimation.cout()).build());
        parents.forEach(t -> messages.envoyer(ecole, new Message(t, null, TypeMessageFamille.ANNONCE, a.getTitre(), valeurs(dto), LIEN_PARENT, a.getId())));
        personnel.forEach(u -> messages.auPersonnel(ecole, u, a.getTitre(), a.getMessage(), null, a.getId()));
        auteur.tracer("ANNONCE", "Annonce", a.getId(), null, a.getTitre() + " : " + a.getNombreDestinataires() + " destinataire(s), " + estimation.cout().stripTrailingZeros().toPlainString() + " F CFA");
        return presenter(a, Map.of());
    }

    static void confirmer(EstimationDto e, boolean confirme) {
        if (e.aConfirmer() && !confirme) {
            throw new RegleGestionException("Ce message part à " + e.destinataires() + " familles, pour environ " + e.cout().stripTrailingZeros().toPlainString() + " F CFA. Confirmez l'envoi.");
        }
    }

    private static Map<String, String> valeurs(AnnonceSaisieDto dto) {
        return Map.of("texte", dto.message().trim());
    }

    private List<Utilisateur> personnel() {
        return utilisateurRepository.findByEtablissementId(TenantContext.get()).stream().filter(u -> Boolean.TRUE.equals(u.getStatutActif()) && !FAMILLES.contains(u.getRole())).toList();
    }

    private List<Tuteur> familles(AnnonceSaisieDto dto) {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        if (annee == null) {
            throw new RegleGestionException("Aucune année scolaire n'est ouverte.");
        }
        if (dto.portee() == PorteeAnnonce.CYCLE && dto.cycle() == null || (dto.portee() == PorteeAnnonce.NIVEAU || dto.portee() == PorteeAnnonce.CLASSE) && dto.cibleId() == null) {
            throw new RegleGestionException("Choisissez à qui s'adresse l'annonce.");
        }
        List<UUID> classes = classeRepository.findByAnneeScolaireIdAndEtablissementId(annee.getId(), TenantContext.get()).stream().filter(c -> switch (dto.portee()) {
            case CLASSE -> c.getId().equals(dto.cibleId());
            case NIVEAU -> c.getNiveau().getId().equals(dto.cibleId());
            case CYCLE -> c.getNiveau().getCycle() == dto.cycle();
            case ETABLISSEMENT -> true;
            case PERSONNEL -> false;
        }).map(Classe::getId).toList();
        return classes.isEmpty() ? List.of() : tuteurRepository.desClasses(classes);
    }

    private Classe classe(UUID id) {
        return classeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Classe", id));
    }

    private Niveau niveau(UUID id) {
        return niveauRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Niveau", id));
    }

    @Transactional(readOnly = true)
    public Page<AnnonceEcoleDto> lister(Pageable page) {
        Page<Annonce> annonces = repository.findByEtablissementIdOrderByDateEnvoiDesc(TenantContext.get(), page);
        Map<UUID, Map<StatutMessageFamille, Long>> suivi = new HashMap<>();
        messageRepository.suiviDesAnnonces(annonces.map(Annonce::getId).getContent()).forEach(l -> suivi.computeIfAbsent((UUID) l[0], x -> new EnumMap<>(StatutMessageFamille.class)).put((StatutMessageFamille) l[1], (Long) l[2]));
        return annonces.map(a -> presenter(a, suivi.getOrDefault(a.getId(), Map.of())));
    }

    private static AnnonceEcoleDto presenter(Annonce a, Map<StatutMessageFamille, Long> suivi) {
        String cible = a.getClasse() != null ? a.getClasse().getNom() : a.getNiveau() != null ? a.getNiveau().getLibelle() : a.getCycle() == null ? null : a.getCycle().name();
        return new AnnonceEcoleDto(a.getId(), a.getDateEnvoi(), a.getTitre(), a.getMessage(), a.getPortee(), cible, a.getExpediteur() == null ? null : a.getExpediteur().getPrenom() + " " + a.getExpediteur().getNom(),
                a.getNombreDestinataires(), a.getCoutEstime(), suivi);
    }
}
