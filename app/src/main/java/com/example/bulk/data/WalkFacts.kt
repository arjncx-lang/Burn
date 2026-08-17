package com.example.bulk.data

import kotlin.random.Random

/** Shown until 4,000 steps — reasons to keep walking. */
internal val WALK_BAITS = listOf(
    "A daily walk is one of the few habits proven to lower heart-attack risk.",
    "Long sitting raises heart risk. Standing up and walking starts to undo that.",
    "Most heart attacks are linked to blocked arteries. Walking helps keep blood moving.",
    "High blood pressure is silent. A regular walk is one of the safest ways to bring it down.",
    "Walking after meals helps sugar leave the blood. That protects the heart and the eyes.",
    "Diabetes and heart disease often travel together. Walking helps both.",
    "Your heart is a muscle. Walking is the exercise it was built for.",
    "Even a slow 20-minute walk can ease the load on the heart for hours.",
    "People who walk most days have fewer heart attacks in large studies.",
    "Clogged leg arteries cause pain while walking. Daily walking is also the treatment.",
    "A walk today is cheaper and safer than another tablet — ask your doctor, then walk.",
    "Stroke risk falls when blood pressure and sugar are better. Walking helps both.",
    "Keep going. The first 4,000 steps are where many people stop. Do not stop.",
    "Your family needs you healthy. This walk is for them as much as for you.",
    "One more round of the park is real medicine for the heart.",
    "If you sit after a heavy lunch, sugar stays high. A short walk is the antidote.",
    "Doctors write 'walk 30 minutes' before they write many other things.",
    "You do not need to run. Steady walking already protects the heart.",
    "Every 1,000 extra steps is linked to a little less chance of heart disease.",
    "The goal is not speed. The goal is to finish today's walk."
)

/** Shown after 4,000 — body-part and disease facts, picked once per screen open. */
internal val WALK_FACTS = listOf(
    "Heart: walking trains the heart to pump more blood with less effort.",
    "Heart attack: regular walkers have a lower risk of a first heart attack.",
    "Arteries: walking helps keep them more flexible, so blood flows with less force.",
    "Blood pressure: a walk can keep BP lower for several hours afterwards.",
    "Sugar: walking after food helps muscles take sugar out of the blood.",
    "Pancreas: better sugar use means less strain on insulin, day after day.",
    "Cholesterol: walking over weeks tends to raise the good kind (HDL).",
    "Stroke: better BP and circulation from walking lowers stroke risk.",
    "Lungs: you take deeper breaths. More oxygen reaches the brain and heart.",
    "Brain: more blood flow during a walk. Memory and attention get a lift.",
    "Brain: people who walk regularly have a lower risk of later memory loss.",
    "Eyes: long-distance looking while walking rests eyes tired from TV and phone.",
    "Knees: joint fluid moves when you walk, so stiffness eases.",
    "Hips and back: sitting tightens them. Walking loosens the same muscles.",
    "Bones: walking is weight-bearing. Bones stay stronger with it.",
    "Legs: calf muscles act like a second heart and push blood back up.",
    "Feet: better circulation means warmer feet and healthier skin.",
    "Stomach: walking after a meal helps digestion and reduces heaviness.",
    "Bowels: daily walking often eases constipation.",
    "Sleep: a daytime walk is linked to falling asleep more easily at night.",
    "Mood: stress hormones usually fall after 20–30 minutes of walking.",
    "Weight: you have burned {kcal} kcal. The waist changes slowly, then surely.",
    "Kidneys: better BP from walking also protects the kidneys over years.",
    "Immunity: moderate daily walking is linked to fewer common infections.",
    "Balance: walking every day means fewer falls as the years go on.",
    "Independence: walkers after 50 stay on their own feet longer, on average.",
    "Joints: soft regular steps are kinder than sudden running.",
    "Liver: walking helps the body use fat and sugar, which eases the liver.",
    "You burned {kcal} kcal — about one samosa or a sweet chai.",
    "Around 7,000–8,000 steps a day is where big studies see most heart benefit.",
    "The 10,000-step number started in Japan. Real benefit begins well before that.",
    "WHO asks for about 150 minutes of moderate activity a week. This walk counts.",
    "An evening walk after dinner is an old Indian habit. Science still agrees.",
    "You have already done more for your heart today than sitting would have."
)

internal val WALK_FACTS_8K = listOf(
    "8,000 steps. This is the range many heart studies praise most.",
    "At this level, the heart and sugar system have both done real work.",
    "{kcal} kcal today — quiet work that lowers long-term heart risk.",
    "Very few city adults reach this on a normal day. Your heart notices."
)

internal val WALK_FACTS_10K = listOf(
    "10,000 steps. You walked more than most adults do in a day.",
    "This much walking is linked to lower heart-attack risk and better sleep.",
    "Burned {kcal} kcal. Close to a proper meal walked off.",
    "Keep this most days. The science is in the habit, not one record."
)

internal val WALK_FACTS_12K = listOf(
    "Past 10,000, extra steps still help stamina, BP and the heart.",
    "Few people walk this far. You have given the heart a full session.",
    "Burned {kcal} kcal. Rest well — the body repairs after a long walk.",
    "This much daily walking is strongly linked to a longer life."
)

internal fun formatWalkFact(template: String, kcal: Int): String =
    template.replace("{kcal}", kcal.toString())

internal fun pickWalkFact(steps: Int, kcal: Int, previous: String, rng: Random = Random.Default): String {
    val pool = buildList {
        if (steps < 4_000) {
            addAll(WALK_BAITS)
        } else {
            addAll(WALK_FACTS)
            if (steps >= 8_000) addAll(WALK_FACTS_8K)
            if (steps >= 10_000) addAll(WALK_FACTS_10K)
            if (steps >= 12_000) addAll(WALK_FACTS_12K)
        }
    }.map { formatWalkFact(it, kcal) }
    val options = pool.filter { it != previous }.ifEmpty { pool }
    return options[rng.nextInt(options.size)]
}
