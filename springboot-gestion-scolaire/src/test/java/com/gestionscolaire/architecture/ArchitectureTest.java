package com.gestionscolaire.architecture;

import com.gestionscolaire.model.enums.Cycle;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Tag;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Règles d'architecture du plan "profils d'établissement" (étape 2), adaptées à l'organisation
 * réelle du code (paquets par couche : service.impl, controller...) :
 * <ol>
 *   <li>les services de notation, bulletins, décisions et cartes ne testent jamais le cycle :
 *       toute règle propre à un cycle passe par ReglesCycle ;</li>
 *   <li>le socle ne dépend pas du futur module université (paquet ..universite.., étape 8).</li>
 * </ol>
 */
@Tag("etape-2")
@AnalyzeClasses(packages = "com.gestionscolaire", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule servicesMetierSansTestDeCycle =
            noClasses().that().resideInAPackage("..service..")
                    .and().haveSimpleNameStartingWith("Note")
                    .or().haveSimpleNameStartingWith("Bulletin")
                    .or().haveSimpleNameStartingWith("DecisionFinAnnee")
                    .or().haveSimpleNameStartingWith("CarteEleve")
                    .or().haveSimpleNameStartingWith("Evaluation")
                    .should().dependOnClassesThat().areAssignableTo(Cycle.class)
                    .because("toute règle propre à un cycle passe par ReglesCycle, pas par un if sur le cycle");

    @ArchTest
    static final ArchRule socleIndependantDeLUniversite =
            noClasses().that().resideOutsideOfPackage("..universite..")
                    .should().dependOnClassesThat().resideInAPackage("..universite..")
                    .allowEmptyShould(true)
                    .because("l'université est un module distinct : le socle ne doit pas en dépendre");
}
