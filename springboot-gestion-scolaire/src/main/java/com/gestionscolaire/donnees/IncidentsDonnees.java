package com.gestionscolaire.donnees;

import com.gestionscolaire.dto.DonneesEcoleDtos.IncidentDonneesDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.IncidentDonnees;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.IncidentDonneesRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Registre des fuites et pertes de données : rien ne s'y supprime, et un incident clos ne change plus (DCP-09). */
@Service
@RequiredArgsConstructor
@Transactional
public class IncidentsDonnees {

    private final IncidentDonneesRepository repository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<IncidentDonneesDto> lister() {
        return repository.findByEtablissementIdOrderByDetecteLeDescEnregistreLeDesc(TenantContext.get()).stream().map(i -> {
            Utilisateur par = i.getEnregistrePar();
            return new IncidentDonneesDto(i.getId(), i.getDetecteLe(), i.getDescription(), i.getConcernes(), i.getMesures(), i.getAutoriteLe(), i.getFamillesLe(), i.getClosLe(), par == null ? null : par.getPrenom() + " " + par.getNom());
        }).toList();
    }

    public UUID enregistrer(UUID id, IncidentDonneesDto dto) {
        IncidentDonnees i = id == null ? IncidentDonnees.builder().enregistreLe(LocalDateTime.now()).enregistrePar(auteur.utilisateur()).build()
                : repository.findByIdAndEtablissementId(id, TenantContext.get()).orElseThrow(() -> new ResourceNotFoundException("Incident", id));
        if (i.getClosLe() != null) {
            throw new RegleGestionException("Cet incident est clos : il ne change plus.");
        }
        if (Stream.of(dto.autoriteLe(), dto.famillesLe(), dto.closLe()).anyMatch(d -> d != null && d.isBefore(dto.detecteLe()))) {
            throw new RegleGestionException("Aucune de ces dates ne peut être avant la découverte de l'incident.");
        }
        String mesures = vide(dto.mesures());
        if (dto.closLe() != null && mesures == null) {
            throw new RegleGestionException("Avant de clore, écrivez ce qui a été fait.");
        }
        String avant = id == null ? null : etat(i);
        i.setDetecteLe(dto.detecteLe());
        i.setDescription(dto.description().trim());
        i.setConcernes(vide(dto.concernes()));
        i.setMesures(mesures);
        i.setAutoriteLe(dto.autoriteLe());
        i.setFamillesLe(dto.famillesLe());
        i.setClosLe(dto.closLe());
        i = repository.save(i);
        auteur.tracer(id == null ? "INCIDENT_DONNEES" : "INCIDENT_DONNEES_SUIVI", "IncidentDonnees", i.getId(), avant, etat(i));
        return i.getId();
    }

    private static String etat(IncidentDonnees i) {
        return "Découvert le " + i.getDetecteLe() + ", autorité : " + date(i.getAutoriteLe()) + ", familles : " + date(i.getFamillesLe()) + ", clos : " + date(i.getClosLe());
    }

    private static String date(LocalDate jour) {
        return jour == null ? "non" : jour.toString();
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }
}
