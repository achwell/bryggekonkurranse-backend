package no.bryggerkonkurranse.service

import org.springframework.stereotype.Service

@Service
class BeerRankingPositionService {
    internal fun rank(beers: List<ScoredBeer>): List<RankedBeer> {
        val sorted =
            beers.sortedWith { first, second ->
                second.compareRank(first).takeIf { it != 0 }
                    ?: checkNotNull(first.entry.id).compareTo(checkNotNull(second.entry.id))
            }
        var position = 0
        return sorted.mapIndexed { index, scored ->
            if (index == 0 || scored.compareRank(sorted[index - 1]) != 0) {
                position = index + 1
            }
            RankedBeer(position = position, scored = scored)
        }
    }
}
