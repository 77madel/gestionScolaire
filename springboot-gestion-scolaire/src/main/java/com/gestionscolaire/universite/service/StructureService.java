package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.LimiteCompte;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.TypeUnite;
import com.gestionscolaire.universite.model.Unite;
import com.gestionscolaire.universite.repository.CampagneRepository;
import com.gestionscolaire.universite.repository.FormationRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.LimiteCompteRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.TarifRepository;
import com.gestionscolaire.universite.repository.UniteRepository;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import com.gestionscolaire.universite.web.UniversiteDto.UniteDto;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Structure académique : facultés, départements et formations (EF-STR-01, 07, 08). */
@Service
@RequiredArgsConstructor
@Transactional
public class StructureService {

    private final UniteRepository uniteRepository;
    private final FormationRepository formationRepository;
    private final LimiteCompteRepository limiteRepository;
    private final MaquetteRepository maquetteRepository;
    private final TarifRepository tarifRepository;
    private final GroupeRepository groupeRepository;
    private final CampagneRepository campagneRepository;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    // --- Unités ---

    @Transactional(readOnly = true)
    public List<UniteDto> unites() {
        return uniteRepository.findByEtablissementIdOrderByCode(TenantContext.get()).stream().map(this::toDto).toList();
    }

    public UniteDto creerUnite(UniteDto dto) {
        String code = dto.code().trim();
        verifierCodeUniteLibre(code);
        verifierParent(dto, null);
        Unite unite = uniteRepository.save(Unite.builder().parentId(dto.parentId()).type(dto.type())
                .code(code).intitule(dto.intitule().trim()).build());
        contexte.tracer("CREATION_UNITE", "Unite", unite.getId(), null, decrire(unite));
        return toDto(unite);
    }

    public UniteDto modifierUnite(UUID id, UniteDto dto) {
        Unite unite = unite(id);
        String avant = decrire(unite);
        String code = dto.code().trim();
        if (!unite.getCode().equalsIgnoreCase(code)) {
            verifierCodeUniteLibre(code);
        }
        verifierParent(dto, unite);
        unite.setParentId(dto.parentId());
        unite.setType(dto.type());
        unite.setCode(code);
        unite.setIntitule(dto.intitule().trim());
        contexte.tracer("MODIFICATION_UNITE", "Unite", id, avant, decrire(unite));
        return toDto(uniteRepository.save(unite));
    }

    public UniteDto archiverUnite(UUID id, boolean archivee) {
        Unite unite = unite(id);
        if (archivee && (uniteRepository.existsByParentIdAndArchiveeFalse(id)
                || formationRepository.existsByUniteIdAndArchiveeFalse(id))) {
            throw new RegleGestionException("Archivez d'abord les départements et les formations de « "
                    + unite.getIntitule() + " ».");
        }
        if (!archivee && unite.getParentId() != null) {
            verifierUniteActive(unite(unite.getParentId()));
        }
        unite.setArchivee(archivee);
        contexte.tracer(archivee ? "ARCHIVAGE_UNITE" : "REACTIVATION_UNITE", "Unite", id, null, decrire(unite));
        return toDto(uniteRepository.save(unite));
    }

    public void supprimerUnite(UUID id) {
        Unite unite = unite(id);
        if (uniteRepository.existsByParentId(id) || formationRepository.existsByUniteId(id)) {
            throw new RegleGestionException("« " + unite.getIntitule()
                    + " » contient des départements ou des formations : archivez-la au lieu de la supprimer.");
        }
        exigerSansCompte(limiteRepository.existsByUniteId(id), unite.getIntitule());
        uniteRepository.delete(unite);
        contexte.tracer("SUPPRESSION_UNITE", "Unite", id, decrire(unite), null);
    }

    /** Pour les écrans : les formations du compte. Les services, eux, ont besoin de toutes. */
    @Transactional(readOnly = true)
    public List<FormationDto> formationsVisibles() {
        return contexte.perimetre().parFormation(formations(), FormationDto::id);
    }

    /** Les unités du compte, celles qui les contiennent, et celles de ses formations. */
    @Transactional(readOnly = true)
    public List<UniteDto> unitesVisibles() {
        List<UniteDto> toutes = unites();
        if (!contexte.perimetre().limite()) {
            return toutes;
        }
        Set<UUID> visibles = formationsVisibles().stream().map(FormationDto::uniteId).collect(Collectors.toCollection(HashSet::new));
        List<UUID> limites = limiteRepository.findByUtilisateurId(contexte.utilisateurId()).stream().map(LimiteCompte::getUniteId).filter(Objects::nonNull).toList();
        visibles.addAll(limites);
        toutes.stream().filter(u -> limites.contains(u.parentId())).map(UniteDto::id).forEach(visibles::add);
        toutes.stream().filter(u -> visibles.contains(u.id())).map(UniteDto::parentId).filter(Objects::nonNull).toList().forEach(visibles::add);
        return toutes.stream().filter(u -> visibles.contains(u.id())).toList();
    }

    private void exigerSansCompte(boolean limite, String intitule) {
        if (limite) {
            throw new RegleGestionException("Un compte est limité à « " + intitule + " » : changez d'abord son périmètre dans Rôles et droits.");
        }
    }

    // --- Formations ---

    @Transactional(readOnly = true)
    public List<FormationDto> formations() {
        Map<UUID, String> unites = uniteRepository.findByEtablissementIdOrderByCode(TenantContext.get()).stream()
                .collect(Collectors.toMap(Unite::getId, Unite::getIntitule));
        return formationRepository.findByEtablissementIdOrderByCode(TenantContext.get()).stream()
                .map(f -> toDto(f, unites.get(f.getUniteId()))).toList();
    }

    @Transactional(readOnly = true)
    public FormationDto detailFormation(UUID id) {
        Formation formation = formation(id);
        return toDto(formation, unite(formation.getUniteId()).getIntitule());
    }

    public FormationDto creerFormation(FormationDto dto) {
        verifierCodeFormationLibre(dto.code().trim());
        Unite unite = unite(dto.uniteId());
        verifierUniteActive(unite);
        Formation formation = new Formation();
        appliquer(formation, dto);
        formation = formationRepository.save(formation);
        contexte.tracer("CREATION_FORMATION", "Formation", formation.getId(), null, decrire(formation));
        return toDto(formation, unite.getIntitule());
    }

    public FormationDto modifierFormation(UUID id, FormationDto dto) {
        Formation formation = formation(id);
        String avant = decrire(formation);
        if (!formation.getCode().equalsIgnoreCase(dto.code().trim())) {
            verifierCodeFormationLibre(dto.code().trim());
        }
        Unite unite = unite(dto.uniteId());
        if (!unite.getId().equals(formation.getUniteId())) {
            verifierUniteActive(unite);
        }
        if (dto.nombreSemestres() != formation.getNombreSemestres()
                && maquetteRepository.findByFormationIdOrderByVersionDesc(id).stream()
                        .anyMatch(m -> m.getStatut() != StatutMaquette.BROUILLON)) {
            throw new RegleGestionException("Le nombre de semestres ne change plus : une maquette de cette formation "
                    + "est déjà soumise ou validée.");
        }
        appliquer(formation, dto);
        contexte.tracer("MODIFICATION_FORMATION", "Formation", id, avant, decrire(formation));
        return toDto(formationRepository.save(formation), unite.getIntitule());
    }

    public FormationDto archiverFormation(UUID id, boolean archivee) {
        Formation formation = formation(id);
        Unite unite = unite(formation.getUniteId());
        if (!archivee) {
            verifierUniteActive(unite);
        }
        formation.setArchivee(archivee);
        contexte.tracer(archivee ? "ARCHIVAGE_FORMATION" : "REACTIVATION_FORMATION", "Formation", id, null,
                decrire(formation));
        return toDto(formationRepository.save(formation), unite.getIntitule());
    }

    public void supprimerFormation(UUID id) {
        Formation formation = formation(id);
        if (maquetteRepository.existsByFormationId(id) || tarifRepository.existsByFormationId(id)
                || groupeRepository.existsByFormationId(id) || campagneRepository.existsByFormationId(id)) {
            throw new RegleGestionException("« " + formation.getIntitule()
                    + " » est déjà utilisée (maquette, frais, groupe ou campagne) : archivez-la au lieu de la supprimer.");
        }
        exigerSansCompte(limiteRepository.existsByFormationId(id), formation.getIntitule());
        formationRepository.delete(formation);
        contexte.tracer("SUPPRESSION_FORMATION", "Formation", id, decrire(formation), null);
    }

    /** Années d'études de la formation : deux semestres par année. */
    static int niveaux(Formation formation) {
        return (formation.getNombreSemestres() + 1) / 2;
    }

    static void verifierNiveau(Formation formation, int niveau) {
        if (niveau < 1 || niveau > niveaux(formation)) {
            throw new RegleGestionException("« " + formation.getIntitule() + " » compte " + niveaux(formation)
                    + " année(s) d'études : l'année " + niveau + " n'existe pas.");
        }
    }

    Formation formationActive(UUID id) {
        Formation formation = formation(id);
        if (formation.isArchivee()) {
            throw new RegleGestionException("« " + formation.getIntitule() + " » est archivée.");
        }
        return formation;
    }

    Formation formation(UUID id) {
        Formation formation = formationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Formation", id));
        securityService.verifierMemeEtablissement(formation.getEtablissementId());
        return formation;
    }

    Unite unite(UUID id) {
        Unite unite = uniteRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Unité", id));
        securityService.verifierMemeEtablissement(unite.getEtablissementId());
        return unite;
    }

    private void verifierParent(UniteDto dto, Unite existante) {
        if (dto.type() != TypeUnite.DEPARTEMENT) {
            if (dto.parentId() != null) {
                throw new RegleGestionException("Seul un département dépend d'une autre unité.");
            }
            return;
        }
        if (dto.parentId() == null) {
            throw new RegleGestionException("Choisissez la faculté, l'institut ou l'école du département.");
        }
        Unite parent = unite(dto.parentId());
        if (parent.getType() == TypeUnite.DEPARTEMENT || (existante != null && parent.getId().equals(existante.getId()))) {
            throw new RegleGestionException("Un département dépend d'une faculté, d'un institut ou d'une école.");
        }
        if (existante != null && uniteRepository.existsByParentId(existante.getId())) {
            throw new RegleGestionException("« " + existante.getIntitule()
                    + " » contient des départements : elle ne peut pas devenir un département.");
        }
        if (existante == null || !parent.getId().equals(existante.getParentId())) {
            verifierUniteActive(parent);
        }
    }

    private void verifierUniteActive(Unite unite) {
        if (unite.isArchivee()) {
            throw new RegleGestionException("« " + unite.getIntitule() + " » est archivée.");
        }
    }

    private void verifierCodeUniteLibre(String code) {
        if (uniteRepository.existsByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), code)) {
            throw new RegleGestionException("Le code « " + code + " » est déjà utilisé par une autre unité.");
        }
    }

    private void verifierCodeFormationLibre(String code) {
        if (formationRepository.existsByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), code)) {
            throw new RegleGestionException("Le code « " + code + " » est déjà utilisé par une autre formation.");
        }
    }

    private void appliquer(Formation formation, FormationDto dto) {
        formation.setUniteId(dto.uniteId());
        formation.setCode(dto.code().trim());
        formation.setIntitule(dto.intitule().trim());
        formation.setDiplome(dto.diplome());
        formation.setDomaine(vide(dto.domaine()));
        formation.setMention(vide(dto.mention()));
        formation.setSpecialite(vide(dto.specialite()));
        formation.setNombreSemestres(dto.nombreSemestres());
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private static String decrire(Unite u) {
        return u.getType() + " " + u.getCode() + " " + u.getIntitule();
    }

    private static String decrire(Formation f) {
        return f.getCode() + " " + f.getIntitule() + " (" + f.getNombreSemestres() + " semestres)";
    }

    private UniteDto toDto(Unite u) {
        return new UniteDto(u.getId(), u.getParentId(), u.getType(), u.getCode(), u.getIntitule(), u.isArchivee());
    }

    private FormationDto toDto(Formation f, String uniteIntitule) {
        return new FormationDto(f.getId(), f.getUniteId(), uniteIntitule, f.getCode(), f.getIntitule(), f.getDiplome(),
                f.getDomaine(), f.getMention(), f.getSpecialite(), f.getNombreSemestres(), f.isArchivee());
    }
}
