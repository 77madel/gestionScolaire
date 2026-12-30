package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.PretManuel;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.PretManuelRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Manuels prêtés, un par un ou à toute une classe, et leur retour (VIE-06). */
@Service
@RequiredArgsConstructor
@Transactional
public class Manuels {

    private final PretManuelRepository repository;
    private final ElevesPresents eleves;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<PretManuelDto> enCours() {
        return presenter(repository.findByEtablissementIdAndDateRetourIsNullOrderByTitreAscNumeroExemplaireAsc(TenantContext.get()));
    }

    @Transactional(readOnly = true)
    public List<PretManuelDto> deLEleve(UUID eleveId) {
        return presenter(repository.findByEleveIdInOrderByDatePretDesc(List.of(eleveId)));
    }

    private List<PretManuelDto> presenter(List<PretManuel> prets) {
        Map<UUID, Inscription> classes = prets.isEmpty() ? Map.of() : eleves.parEleve();
        LocalDate jour = LocalDate.now();
        return prets.stream().map(p -> new PretManuelDto(p.getId(), p.getEleve().getId(), ElevesPresents.nom(p.getEleve()), ElevesPresents.classe(classes, p.getEleve().getId()), p.getTitre(), p.getNumeroExemplaire(), p.getDatePret(),
                p.getRetourPrevu(), p.getDateRetour(), p.getEtatRetour(), p.getDateRetour() == null && p.getRetourPrevu() != null && p.getRetourPrevu().isBefore(jour))).toList();
    }

    /** Les élèves d'une classe, à qui remettre un exemplaire. */
    @Transactional(readOnly = true)
    public List<PersonneDto> classe(UUID classeId) {
        return eleves.parEleve().values().stream().filter(i -> i.getClasse().getId().equals(classeId) && i.getEleve().getStatutScolarite() != StatutScolarite.SORTI)
                .map(i -> new PersonneDto(i.getEleve().getId(), i.getEleve().getNom() + " " + i.getEleve().getPrenom())).sorted(Comparator.comparing(PersonneDto::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public void preter(PretSaisiDto dto) {
        LocalDate jour = LocalDate.now();
        if (dto.retourPrevu() != null && dto.retourPrevu().isBefore(jour)) {
            throw new RegleGestionException("Le retour est prévu à une date à venir.");
        }
        String titre = dto.titre().trim();
        Map<UUID, Inscription> presents = eleves.parEleve();
        Set<String> numeros = new HashSet<>();
        for (ExemplairePreteDto x : dto.exemplaires()) {
            String numero = x.numero().trim();
            Inscription i = presents.get(x.eleveId());
            if (i == null || i.getEleve().getStatutScolarite() == StatutScolarite.SORTI) {
                throw new RegleGestionException("Un des élèves choisis n'est plus inscrit. Rechargez la page.");
            }
            if (!numeros.add(numero.toLowerCase()) || repository.existsByEtablissementIdAndTitreIgnoreCaseAndNumeroExemplaireIgnoreCaseAndDateRetourIsNull(TenantContext.get(), titre, numero)) {
                throw new RegleGestionException("L'exemplaire " + numero + " de « " + titre + " » est déjà prêté.");
            }
            repository.save(PretManuel.builder().eleve(i.getEleve()).titre(titre).numeroExemplaire(numero).datePret(jour).retourPrevu(dto.retourPrevu()).build());
        }
        auteur.tracer("MANUELS_PRETES", "PretManuel", TenantContext.get(), null, titre + ", " + dto.exemplaires().size() + " exemplaire(s)");
    }

    public void rendre(RetourManuelsDto dto) {
        for (UUID id : dto.prets()) {
            PretManuel p = pret(id);
            if (p.getDateRetour() != null) {
                throw new RegleGestionException("« " + p.getTitre() + " » n° " + p.getNumeroExemplaire() + " est déjà rendu.");
            }
            p.setDateRetour(LocalDate.now());
            p.setEtatRetour(dto.etat() == null || dto.etat().isBlank() ? null : dto.etat().trim());
        }
        auteur.tracer("MANUELS_RENDUS", "PretManuel", dto.prets().get(0), null, dto.prets().size() + " exemplaire(s)");
    }

    /** Un prêt noté par erreur. */
    public void effacer(UUID id) {
        PretManuel p = pret(id);
        repository.delete(p);
        auteur.tracer("PRET_MANUEL_EFFACE", "PretManuel", id, p.getTitre() + " n° " + p.getNumeroExemplaire() + ", " + ElevesPresents.nom(p.getEleve()), null);
    }

    private PretManuel pret(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prêt", id));
    }
}
