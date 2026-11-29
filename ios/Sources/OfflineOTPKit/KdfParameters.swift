import Foundation

/// Transitional standalone header bounds, not a cryptographic engine.
public enum KdfParameters {
    public static let minSaltBytes = 8
    public static let minTagBytes = 4
    public static let maxTagBytes = 1024
    public static let maxParallelism = 16
    public static let maxMemoryKiB = 262_144
    public static let maxIterations = 64
    public static let maxBlockPasses: Int64 = 1_048_576

    public static func validateParameters(
        saltCount: Int,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
        tagLength: Int
    ) throws {
        guard saltCount >= minSaltBytes, saltCount <= 1024,
              parallelism >= 1, parallelism <= maxParallelism,
              memoryKiB >= 8 * parallelism, memoryKiB <= maxMemoryKiB,
              iterations >= 1, iterations <= maxIterations,
              Int64(memoryKiB) * Int64(iterations) <= maxBlockPasses,
              tagLength >= minTagBytes, tagLength <= maxTagBytes else {
            throw VaultCryptoError.invalidParameters
        }
    }

}
