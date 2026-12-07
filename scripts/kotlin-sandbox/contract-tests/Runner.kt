/**
 * Runs `ui-contract`'s `commonTest` classes on the sandbox JVM.
 *
 * The classes are named on the command line (the sandbox lists them from the directory, so a new test
 * file needs no edit here). A method annotated with the sandbox `kotlin.test.Test` is called on a fresh
 * instance; anything it throws is reported as a failure and makes the run exit non-zero.
 */
fun main(args: Array<String>) {
    var run = 0
    var failed = 0
    val loader = ClassLoader.getSystemClassLoader()
    for (name in args) {
        val type = Class.forName(name, true, loader)
        for (method in type.declaredMethods.sortedBy { it.name }) {
            val annotations = method.annotations.map { it.annotationClass.simpleName }
            if ("Test" !in annotations) continue
            if ("Ignore" in annotations) {
                println("SKIP  $name.${method.name}")
                continue
            }
            run++
            try {
                method.invoke(type.getDeclaredConstructor().newInstance())
            } catch (failure: Throwable) {
                failed++
                val cause = failure.cause ?: failure
                println("FAIL  $name.${method.name}: ${cause.message}")
            }
        }
    }
    println("contract tests: $run ran, $failed failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}
