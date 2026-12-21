plugins {
    id("net.kyori.indra.publishing")
}

indra {
    publishSnapshotsTo("paperSnapshots", "https://repo.papermc.io/repository/maven-snapshots/")
    publishReleasesTo("paperReleases", "https://repo.papermc.io/repository/maven-releases/")
    val isCubi = project.name == "cubiutil"
    if (isCubi) {
        license {
            spdx("AGPL-3.0-only")
            name("GNU Affero General Public License v3.0 only")
            url("https://www.gnu.org/licenses/agpl-3.0.html")
        }
        github("Cubicake", "ParallelepipedLeafPile")
    } else {
        gpl3OnlyLicense()
        github("Tuinity", "LeafPile")
    }
    configurePublications {
        pom {
            developers {
                developer {
                    id = if (isCubi) "Cubicake" else "spottedleaf"
                }
            }
        }
    }
    signWithKeyFromProperties("signingKey", "signingPassword")
}
