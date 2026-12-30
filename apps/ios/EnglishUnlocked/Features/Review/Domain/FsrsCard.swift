import Foundation

nonisolated struct FsrsCard {
  enum State: String {
    case new = "NEW", learning = "LEARNING", review = "REVIEW", relearning = "RELEARNING"
  }

  enum Rating: Int, Decodable {
    case again = 1, hard, good, easy
  }

  let due: Date
  var state: State = .new
  var step: Int?
  var difficulty: Double?
  var stability: Double?
  var lastReview: Date?

  func review(_ rating: Rating, at: Date, retention: Double, draw: Double)
    -> (card: FsrsCard, retrievabilityBefore: Double)
  {
    let elapsed = lastReview.map { max(0, floor(at.timeIntervalSince($0) / 86400)) } ?? 0
    let r = stability.map { pow(1 + Self.factor * elapsed / $0, -0.5) } ?? 0
    let nextDifficulty = difficulty.map { Self.updateDifficulty($0, rating) }
      ?? Self.initialDifficulty(rating)
    let nextStability: Double
    if let stability, let difficulty {
      nextStability = Self.updateStability(stability, difficulty, r, elapsed, rating)
    } else {
      nextStability = Self.weights[rating.rawValue - 1]
    }

    let schedule = schedule(rating, stability: nextStability, retention: retention, draw: draw)
    let card = FsrsCard(
      due: at.addingTimeInterval(schedule.seconds), state: schedule.state, step: schedule.step,
      difficulty: nextDifficulty, stability: nextStability, lastReview: at)
    return (card, r)
  }

  // FSRS-5, py-fsrs 5.1.3. See tests/fsrs/LICENSE-py-fsrs.
  private static let weights = [
    0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575,
    0.1192, 1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
  ]
  private static let factor = pow(0.9 as Double, -2.0) - 1

  private static func initialDifficulty(_ rating: Rating) -> Double {
    let d = weights[4] - exp(weights[5] * Double(rating.rawValue - 1)) + 1
    return min(10, max(1, d))
  }

  private static func updateDifficulty(_ difficulty: Double, _ rating: Rating) -> Double {
    let delta = -weights[6] * Double(rating.rawValue - 3)
    let damped = difficulty + (10 - difficulty) * delta / 9
    let d = weights[7] * initialDifficulty(.easy) + (1 - weights[7]) * damped
    return min(10, max(1, d))
  }

  private static func updateStability(
    _ s: Double, _ d: Double, _ r: Double, _ days: Double, _ rating: Rating
  ) -> Double {
    let w = weights
    if days == 0 {
      return s * exp(w[17] * (Double(rating.rawValue - 3) + w[18]))
    }
    if rating == .again {
      let forgotten = w[11] * pow(d, -w[12]) * (pow(s + 1, w[13]) - 1) * exp((1 - r) * w[14])
      return min(forgotten, s / exp(w[17] * w[18]))
    }
    let modifier = rating == .hard ? w[15] : (rating == .easy ? w[16] : 1)
    let growth = exp(w[8]) * (11 - d) * pow(s, -w[9]) * (exp((1 - r) * w[10]) - 1)
    return s * (1 + growth * modifier)
  }

  private func schedule(_ rating: Rating, stability: Double, retention: Double, draw: Double)
    -> (state: State, step: Int?, seconds: TimeInterval)
  {
    switch (state, rating) {
    case (.review, .again), (.relearning, .again): return (.relearning, 0, 600)
    case (.relearning, .hard): return (.relearning, 0, 900)
    case (.new, .again), (.learning, .again): return (.learning, 0, 60)
    case (.new, .hard), (.learning, .hard):
      return (.learning, step ?? 0, step == 1 ? 600 : 330)
    case (.new, .good) where step == nil, (.learning, .good) where step == 0:
      return (.learning, 1, 600)
    default:
      let days = stability / Self.factor * (pow(retention, -2) - 1)
      return (.review, nil, Self.fuzz(days, draw: draw) * 86400)
    }
  }

  private static func fuzz(_ interval: Double, draw: Double) -> Double {
    // Python round uses ties to even. Keep the same rule for all three rounding stages.
    let days = min(36500, max(1, interval.rounded(.toNearestOrEven)))
    guard days >= 2.5 else { return days }
    var delta = 1 + 0.15 * (min(days, 7) - 2.5)
    delta += 0.1 * max(0, min(days, 20) - 7)
    delta += 0.05 * max(0, days - 20)
    let lower = max(2, (days - delta).rounded(.toNearestOrEven))
    let upper = min(36500, (days + delta).rounded(.toNearestOrEven))
    return min(36500, (draw * (upper - lower + 1) + lower).rounded(.toNearestOrEven))
  }
}
