import Foundation
import Shared

/// The credits' lines.
enum CreditsText {
    /// "by author · CC BY 4.0".
    static func credit(_ credit: CreditItem) -> String {
        "\(String(localized: .creditsAuthor(credit.author))) · \(credit.license.label)"
    }
}
