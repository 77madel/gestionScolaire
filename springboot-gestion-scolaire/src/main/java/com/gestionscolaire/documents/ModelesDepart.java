package com.gestionscolaire.documents;

import com.gestionscolaire.dto.DocumentsDtos.VariableDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Textes de départ des documents, et mots entre accolades que l'école peut y mettre (DOC-03). */
final class ModelesDepart {

    static final String EN_TETE = "RÉPUBLIQUE DU MALI\nUn Peuple, Un But, Une Foi\nMinistère de l'Éducation nationale";
    private static final Pattern VARIABLE = Pattern.compile("\\{([^{}]*)}");

    record Modele(String titre, String texte) {
    }

    private ModelesDepart() {
    }

    static Modele depart(TypeDocumentScolaire type) {
        return switch (type) {
            case CERTIFICAT_SCOLARITE -> new Modele("CERTIFICAT DE SCOLARITÉ", """
                    La direction de {etablissement} certifie que l'élève {prenom} {nom}, né{e} {naissance}{filiation}, matricule {matricule}, {inscrit} en classe de {classe} pour l'année scolaire {annee}.

                    Ce certificat lui est délivré pour servir et valoir ce que de droit.""");
            case CERTIFICAT_TRANSFERT -> new Modele("CERTIFICAT DE TRANSFERT", """
                    La direction de {etablissement} certifie que l'élève {prenom} {nom}, né{e} {naissance}{filiation}, matricule {matricule}, a suivi les cours de la classe de {classe} pendant l'année scolaire {annee}.

                    L'élève quitte l'établissement par transfert à la date du {date_sortie}.

                    Ce certificat lui est délivré pour son inscription dans un autre établissement.""");
            case ATTESTATION_FREQUENTATION -> new Modele("ATTESTATION DE FRÉQUENTATION", """
                    La direction de {etablissement} atteste que l'élève {prenom} {nom}, né{e} {naissance}, matricule {matricule}, suit les cours de la classe de {classe} depuis le {date_inscription}, au titre de l'année scolaire {annee}.

                    Cette attestation lui est délivrée pour servir et valoir ce que de droit.""");
            case RELEVE_NOTES -> new Modele("RELEVÉ DE NOTES", """
                    Élève : {prenom} {nom}, né{e} {naissance}
                    Matricule : {matricule}
                    Classe : {classe}, année scolaire {annee}""");
            case LISTE_CLASSE -> new Modele("LISTE DE LA CLASSE {classe}", """
                    Année scolaire {annee}, {effectif} élèves, dont {filles} filles.
                    Professeur principal : {professeur}""");
        };
    }

    static Map<String, String> variables(TypeDocumentScolaire type) {
        Map<String, String> v = new LinkedHashMap<>();
        if (type == TypeDocumentScolaire.LISTE_CLASSE) {
            v.put("classe", "nom de la classe");
            v.put("niveau", "niveau de la classe");
            v.put("effectif", "nombre d'élèves");
            v.put("filles", "nombre de filles");
            v.put("professeur", "professeur principal");
        } else {
            v.put("nom", "nom de l'élève");
            v.put("prenom", "prénom");
            v.put("naissance", "« le 05/01/2013 à Ségou »");
            v.put("filiation", "« , fils de … et de … », ou rien si les parents ne sont pas connus");
            v.put("e", "le « e » du féminin, comme dans né{e}");
            v.put("matricule", "matricule de l'école");
            v.put("matricule_officiel", "matricule officiel");
            v.put("classe", "classe de l'année choisie");
            v.put("niveau", "niveau de la classe");
            v.put("inscrit", "« est inscrit », ou « a été inscrit » pour une année passée");
            v.put("date_inscription", "date d'inscription cette année-là");
            if (type == TypeDocumentScolaire.CERTIFICAT_TRANSFERT) {
                v.put("date_sortie", "date du départ");
            }
        }
        v.put("annee", "année scolaire");
        v.put("etablissement", "nom de l'école");
        v.put("ville", "ville des réglages");
        v.put("date", "date du jour");
        return v;
    }

    static List<VariableDto> variablesDto(TypeDocumentScolaire type) {
        return variables(type).entrySet().stream().map(e -> new VariableDto(e.getKey(), e.getValue())).toList();
    }

    /** Un mot entre accolades inconnu serait imprimé tel quel : il est refusé à la saisie. */
    static void verifier(TypeDocumentScolaire type, String texte) {
        List<String> inconnus = new ArrayList<>();
        Matcher m = VARIABLE.matcher(texte);
        while (m.find()) {
            if (!variables(type).containsKey(m.group(1))) {
                inconnus.add("{" + m.group(1) + "}");
            }
        }
        if (!inconnus.isEmpty()) {
            throw new RegleGestionException("Ce document ne connaît pas " + String.join(", ", inconnus) + ".");
        }
    }

    static String remplir(String texte, Map<String, String> valeurs) {
        return VARIABLE.matcher(texte).replaceAll(m -> Matcher.quoteReplacement(valeurs.getOrDefault(m.group(1), "")));
    }
}
