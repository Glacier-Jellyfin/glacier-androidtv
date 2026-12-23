package io.github.glacier_jellyfin.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import dev.detekt.api.valueOrDefault
import org.jetbrains.kotlin.psi.KtImportDirective

/**
 * The feature packages below `root` import each other only where `allowed`
 * lists it ("home -> parental"), so no new dependency or cycle slips in.
 *
 * Every package may import the ones in `shared`, which also names the top-level
 * declarations of the root package. The packages in `unrestricted` and files in
 * the root package may import everything. Only import directives are checked.
 */
class FeatureImports(config: Config) :
    Rule(
        config,
        "A feature package imports another one only where the config allows it.",
    ) {
    private val root = config.valueOrDefault("root", "")
    private val shared = config.valueOrDefault("shared", emptyList<String>()).toSet()
    private val unrestricted = config.valueOrDefault("unrestricted", emptyList<String>()).toSet()
    private val allowed = config.valueOrDefault("allowed", emptyList<String>()).toSet()

    override fun visitImportDirective(importDirective: KtImportDirective) {
        super.visitImportDirective(importDirective)
        val from = featureOf(importDirective.containingKtFile.packageFqName.asString()) ?: return
        if (from in unrestricted) return
        val to = featureOf(importDirective.importedFqName?.asString().orEmpty()) ?: return
        if (to == from || to in shared || "$from -> $to" in allowed) return
        report(
            Finding(
                Entity.from(importDirective),
                "`$from` must not import from `$to`. Move what both need to a shared package.",
            ),
        )
    }

    /** The first segment of [name] below the root; null for the root itself and anything outside it. */
    private fun featureOf(name: String): String? =
        name.takeIf { it.startsWith("$root.") }?.removePrefix("$root.")?.substringBefore('.')
}
