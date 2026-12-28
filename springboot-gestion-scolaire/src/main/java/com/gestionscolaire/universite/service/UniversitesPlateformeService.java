package com.gestionscolaire.universite.service;

import com.gestionscolaire.dto.FicheUniversiteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Chiffres de toutes les universités pour le SUPER_ADMIN ; en SQL, car il n'appartient à aucun établissement. */
@Service
@RequiredArgsConstructor
public class UniversitesPlateformeService {

    private static final String REQUETE = """
            WITH ouverte AS (
                SELECT u.etablissement_id, a.id, a.libelle FROM univ_annee u JOIN annee_scolaire a ON a.id = u.annee_id WHERE u.etat = 'OUVERTE'),
            inscrits AS (
                SELECT i.etablissement_id, count(DISTINCT i.eleve_id) FILTER (WHERE i.statut = 'VALIDEE') AS etudiants,
                       count(*) FILTER (WHERE i.statut = 'EN_ATTENTE') AS attente
                FROM univ_inscription i JOIN ouverte o ON o.id = i.annee_id GROUP BY i.etablissement_id),
            verses AS (
                SELECT v.etablissement_id, sum(CASE v.type WHEN 'VERSEMENT' THEN v.montant WHEN 'ANNULATION' THEN -v.montant ELSE 0 END) AS verse
                FROM univ_versement v JOIN univ_inscription i ON i.id = v.inscription_id JOIN ouverte o ON o.id = i.annee_id GROUP BY v.etablissement_id),
            unites AS (
                SELECT etablissement_id, count(*) FILTER (WHERE type = 'FACULTE') AS facultes, count(*) FILTER (WHERE type = 'DEPARTEMENT') AS departements
                FROM univ_unite WHERE NOT archivee GROUP BY etablissement_id),
            comptes AS (
                SELECT etablissement_id, count(*) FILTER (WHERE statut_actif) AS comptes,
                       count(*) FILTER (WHERE statut_actif AND role = 'ENSEIGNANT') AS enseignants, max(derniere_connexion) AS connexion
                FROM utilisateur WHERE NOT supprime GROUP BY etablissement_id)
            SELECT e.id, e.nom, e.statut_actif, (SELECT string_agg(o.libelle, ', ' ORDER BY o.libelle DESC) FROM ouverte o WHERE o.etablissement_id = e.id) AS annees,
                   coalesce(i.etudiants, 0) AS etudiants, coalesce(i.attente, 0) AS attente, coalesce(u.facultes, 0) AS facultes, coalesce(u.departements, 0) AS departements,
                   (SELECT count(*) FROM univ_formation f WHERE f.etablissement_id = e.id AND NOT f.archivee) AS formations,
                   coalesce(c.enseignants, 0) AS enseignants, coalesce(c.comptes, 0) AS comptes, coalesce(v.verse, 0) AS verse, c.connexion
            FROM etablissement e
            LEFT JOIN inscrits i ON i.etablissement_id = e.id
            LEFT JOIN verses v ON v.etablissement_id = e.id
            LEFT JOIN unites u ON u.etablissement_id = e.id
            LEFT JOIN comptes c ON c.etablissement_id = e.id
            WHERE e.profil = 'UNIVERSITE'
            ORDER BY e.nom, e.id
            """;

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<FicheUniversiteDto> universites() {
        return jdbc.query(REQUETE, (rs, n) -> new FicheUniversiteDto(rs.getObject("id", UUID.class), rs.getString("nom"), rs.getBoolean("statut_actif"),
                rs.getString("annees"), rs.getLong("etudiants"), rs.getLong("attente"), rs.getLong("facultes"), rs.getLong("departements"),
                rs.getLong("formations"), rs.getLong("enseignants"), rs.getLong("comptes"), rs.getLong("verse"),
                rs.getObject("connexion", LocalDateTime.class)));
    }
}
