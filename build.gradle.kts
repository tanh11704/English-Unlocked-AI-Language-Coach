import org.gradle.api.tasks.options.Option

abstract class AiEval : Exec() {
    @get:Input
    @get:Option(option = "agent", description = "Evaluate only this agent")
    abstract val agent: Property<String>

    @get:Input
    @get:Option(option = "suite", description = "Run smoke or full")
    abstract val suite: Property<String>

    init {
        agent.convention("")
        suite.convention("full")
        executable("python3")
    }

    @TaskAction
    override fun exec() {
        args("evaluation/run.py", "--agent", agent.get(), "--suite", suite.get())
        super.exec()
    }
}

tasks.register<AiEval>("aiEval") {
    group = "verification"
    description = "Evaluate paired prompt versions through the AI gateway"
}

// EUALC-32 will add the SRS module and its shared vectors.
findProject(":modules:srs")?.run {
    pluginManager.withPlugin("java") {
        tasks.named<Test>("test") {
            inputs.file(rootProject.layout.projectDirectory.file("tests/fsrs/vectors.json"))
                .withPropertyName("fsrsVectors")
                .withPathSensitivity(PathSensitivity.RELATIVE)
        }
    }
}
