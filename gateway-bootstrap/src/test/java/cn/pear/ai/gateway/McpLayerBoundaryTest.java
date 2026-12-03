package cn.pear.ai.gateway;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

/**
 * 检查网关模块依赖方向及 MCP 消息用例的技术边界。
 *
 * @author LTWind
 * @date 2026/12/03
 */
class McpLayerBoundaryTest {
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("cn.pear.ai.gateway");

    @Test
    @DisplayName("MCP 入口、应用、领域和基础设施遵守模块依赖方向")
    void checksProductionClassDependencies() {
        ArchRuleDefinition.noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat()
                .resideInAnyPackage("..application..", "..infrastructure..", "..interfaces..",
                        "org.apache.ibatis..", "org.springframework.transaction..", "com.fasterxml.jackson..")
                .check(PRODUCTION_CLASSES);
        ArchRuleDefinition.noClasses().that().resideInAPackage("..application..").should().dependOnClassesThat()
                .resideInAnyPackage("..infrastructure..", "..interfaces..", "org.apache.ibatis..",
                        "org.springframework.data.redis..", "java.net.http..", "com.fasterxml.jackson..")
                .check(PRODUCTION_CLASSES);
        ArchRuleDefinition.noClasses().that().resideInAPackage("..interfaces..").should().dependOnClassesThat()
                .resideInAnyPackage("..infrastructure..", "..domain..service..", "..domain..adapter.port..")
                .check(PRODUCTION_CLASSES);
        ArchRuleDefinition.noClasses().that().resideInAPackage("..infrastructure..").should().dependOnClassesThat()
                .resideInAnyPackage("..application..", "..interfaces..").check(PRODUCTION_CLASSES);
    }

    @Test
    @DisplayName("领域服务在 service 包定义接口，由 service.impl 包内的实现通过组件扫描注册")
    void checksDomainServiceContractsAndRegistration() {
        var contracts = PRODUCTION_CLASSES.that(resideInAPackage("..domain..").and(simpleNameEndingWith("Service")));
        assertThat(contracts).isNotEmpty();
        for (JavaClass contract : contracts) {
            assertThat(contract.getPackageName()).endsWith(".service");
            assertThat(contract.isInterface()).as("%s 应为领域服务接口", contract.getName()).isTrue();

            String implementationName = contract.getPackageName() + ".impl." + contract.getSimpleName() + "Impl";
            JavaClass implementation = PRODUCTION_CLASSES.get(implementationName);
            assertThat(implementation.isAssignableTo(contract.getName()))
                    .as("%s 应实现 %s", implementationName, contract.getName()).isTrue();
            assertThat(implementation.isAnnotatedWith(Service.class))
                    .as("%s 应标注 @Service", implementationName).isTrue();
        }
        ArchRuleDefinition.noMethods().that().areAnnotatedWith(Bean.class).should()
                .haveRawReturnType(resideInAPackage("..domain..service..")).check(PRODUCTION_CLASSES);
    }
}
