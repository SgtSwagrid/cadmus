import org.scalajs.jsenv.nodejs.NodeJSEnv
import sbtunidoc.ScalaUnidocPlugin

ThisBuild / description := "Reads Scaladoc comments at compile time."

ThisBuild / homepage := Some(uri("https://alecdorrington.com/cadmus"))

ThisBuild / organization         := "com.alecdorrington"
ThisBuild / organizationName     := "Alec Dorrington"
ThisBuild / organizationHomepage := Some(uri("https://alecdorrington.com"))

// Still in beta: anything may change between minor versions until 1.0.0.
ThisBuild / versionScheme := Some("early-semver")

ThisBuild / licenses :=
  List("MIT" -> uri("https://opensource.org/licenses/MIT"))

ThisBuild / developers := List(Developer(
  id = "SgtSwagrid",
  name = "Alec Dorrington",
  email = "alecdorrington@gmail.com",
  url = uri("https://github.com/SgtSwagrid"),
))

val scala3 = "3.9.0"

ThisBuild / scalaVersion := scala3

ThisBuild / scalacOptions ++= Seq(
  "-explain",
  "-explain-types",
  "-explain-cyclic",
  "-deprecation",
  "-feature",
  "-unchecked",
  "-Wunused:all",
)

// Whatever is compiled to JavaScript runs in the Node.js that sbt downloads
// itself (see `ManagedNode`), never in one on the `PATH`.
ThisBuild / jsEnv := Def.uncached {
  val node = ManagedNode.nodeExecutable.value.getAbsolutePath
  NodeJSEnv(NodeJSEnv.Config().withExecutable(node))
}

// Every project is named after the library so as not to clash with the
// projects of a build that includes this one by reference. The matrix's sources
// sit in their packages' directories rather than under a package prefix, as
// IntelliJ never gives one to the sources the JVM and JS share.
lazy val cadmus = projectMatrix
  .in(file("."))
  .settings(
    name := "cadmus",

    // A matrix resolves sources against the working directory, which is not
    // this build's base when another build includes it by reference.
    sourceDirectory := (ThisBuild / baseDirectory).value / "src",
    libraryDependencies += "org.scalameta" %% "munit" % "1.3.7" % Test,
  )
  .jvmPlatform(scalaVersions = Seq(scala3))
  .jsPlatform(scalaVersions = Seq(scala3))

// Code using Cadmus compiled with `-Xdrop-docs`, where Scala keeps no comments
// and asking for one throws, to test that each is read as none. The option
// holds for a whole compilation, so these tests sit beside the others, in
// `src/test-without-docs`, but are compiled apart from them.
lazy val `cadmus-without-docs` = projectMatrix
  .in(file("."))
  .dependsOn(cadmus)
  .settings(
    publish / skip := true,
    scalacOptions += "-Xdrop-docs",
    Compile / unmanagedSourceDirectories   := Nil,
    Compile / unmanagedResourceDirectories := Nil,
    Test / unmanagedSourceDirectories      := Seq(
      (ThisBuild / baseDirectory).value / "src" / "test-without-docs" / "scala",
    ),
    Test / unmanagedResourceDirectories    := Nil,
    libraryDependencies += "org.scalameta" %% "munit" % "1.3.7" % Test,
  )
  .jvmPlatform(scalaVersions = Seq(scala3))
  .jsPlatform(scalaVersions = Seq(scala3))

lazy val `cadmus-root` = project
  .in(file("."))
  .enablePlugins(ScalaUnidocPlugin)
  .aggregate((cadmus.projectRefs ++ `cadmus-without-docs`.projectRefs) *)
  .settings(
    publish / skip := true,

    // The root shares the matrix's directory, so must not build its sources.
    Compile / unmanagedSourceDirectories   := Nil,
    Test / unmanagedSourceDirectories      := Nil,
    Compile / unmanagedResourceDirectories := Nil,
    Test / unmanagedResourceDirectories    := Nil,

    // The JS side would only document the same sources again.
    ScalaUnidoc / unidoc / unidocProjectFilter :=
      inProjects(cadmus.jvm(scala3)),
    // sbt already names the project to Scaladoc, after its artifact, so that
    // name is replaced: an option given twice is warned of.
    ScalaUnidoc / unidoc / scalacOptions ~= { options =>
      val (before, after) = options.span(_ != "-project")
      before ++ Seq("-project", "Cadmus") ++ after.drop(2)
    },
  )
