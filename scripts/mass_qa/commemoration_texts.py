"""Texts of the second prayers that no other Mass of the app has, where Divinum
Officium has none in the language, leaves the English, or prints another
prayer's translation; and the misprints repaired in the texts taken from it.
Used by build_commemorations.py."""

# [(the Latin, or its first words), {language: text}]
TEXTS = [
    ("Deus, qui beátum Gabriélem dulcíssimæ Matris tuæ dolóres", {
        "es": "Oh Dios, que enseñaste al bienaventurado Gabriel a meditar sin cesar los dolores de tu dulcísima Madre, y por ella lo elevaste a la gloria de la santidad y de los milagros: concédenos, por su intercesión y ejemplo, asociarnos de tal modo a las lágrimas de tu Madre, que seamos salvados por su maternal protección."}),
    ("Deus, qui nos beáti Eusébii Confessóris", {
        "es": "Oh Dios, que nos alegras con la solemnidad anual de tu santo confesor Eusebio: concédenos propicio que, celebrando su nacimiento al cielo, imitemos también sus obras.",
        "fr": "Ô Dieu, qui nous réjouissez chaque année par la solennité du bienheureux Eusèbe, votre confesseur : puisque nous honorons sa naissance au ciel, accordez, dans votre bonté, que nous imitions aussi ses œuvres."}),
    ("Hóstias tibi, Dómine, beátæ Sabínæ", {
        "fr": "Recevez avec bonté, Seigneur, les hosties offertes pour honorer les mérites de la bienheureuse Sabine, votre Martyre, et faites qu’elles nous procurent un continuel secours."}),
    ("Hóstias tibi, Dómine, beáti Petri Mártyris tui atque Pontíficis", {
        "es": "Recibe benigno, Señor, las ofrendas dedicadas a los méritos de tu santo Mártir y Obispo Pedro: y haz que nos aprovechen para perpetuo auxilio."}),
    ("Deus, qui omnes hómines vis salvos fíeri, et ad agnitiónem veritátis veníre: mitte", {
        "fr": "Ô Dieu, qui voulez que tous les hommes soient sauvés et parviennent à la connaissance de la vérité : envoyez, nous vous en prions, des ouvriers à votre moisson, et donnez-leur d’annoncer votre parole en toute confiance ; afin que votre parole se répande et soit glorifiée, et que toutes les nations vous connaissent, vous, le seul vrai Dieu, et celui que vous avez envoyé, Jésus-Christ votre Fils, notre Seigneur."}),
    ("Protéctor noster, áspice, Deus, et réspice in fáciem Christi tui, qui dedit redemptiónem", {
        "fr": "Ô Dieu, notre protecteur, regardez, et jetez les yeux sur la face de votre Christ, qui s’est livré lui-même en rançon pour tous : et faites que, du lever du soleil à son coucher, votre nom soit glorifié parmi les nations, et qu’en tout lieu soit sacrifiée et offerte à votre nom une oblation pure."}),
    ("Gregem tuum, Pastor ætérne, placátus inténde: et, per beátum Marcum", {
        "eng": "Look forgivingly on thy flock, Eternal Shepherd, and keep it in thy constant protection, by the intercession of blessed Mark thy Sovereign Pontiff, whom thou didst constitute Shepherd of the whole Church.",
        "es": "Mira aplacado a tu rebaño, Pastor eterno: y guárdalo con tu continua protección, por intercesión de tu santo Sumo Pontífice Marcos, a quien constituiste pastor de toda la Iglesia.",
        "fr": "Pasteur éternel, considérez avec bonté votre troupeau, et gardez-le sous la constante protection du bienheureux Marc, souverain pontife, que vous avez constitué pasteur de toute l’Église."}),
    ("Præsens oblátio fiat, Dómine, pópulo tuo salutáris: pro quo dignátus es Patri tuo", {
        "eng": "May the offering here before You, O Lord, bring safety to Your people, for whom You mercifully offered Yourself a living victim to the Father,"}),
    ("Da, quǽsumus, Dómine, fidélibus pópulis Sanctórum tuórum semper veneratióne lætári", {
        "es": "Concede, te rogamos, Señor, a tu pueblo fiel alegrarse siempre en la veneración de tus Santos, y verse protegido por su perpetua súplica."}),
    ("Deus, qui Ecclésiam tuam, in apostólicæ petræ soliditáte fundátam, ab infernárum éruis terróre portárum: præsta, quǽsumus; ut, intercedénte beáto Urbáno", {
        "es": "Oh Dios, que libras de los terrores del infierno a tu Iglesia, fundada sobre la solidez de la roca apostólica: concédele, te suplicamos, que, por la intercesión del bienaventurado Urbano, tu Mártir y Sumo Pontífice, permanezca firme en tu verdad y goce siempre de la seguridad de tu protección.",
        "fr": "Ô Dieu, qui arrachez à la terreur des portes de l’enfer votre Église, fondée sur la solidité de la pierre apostolique : faites, nous vous en prions, que, par l’intercession du bienheureux Urbain, votre Martyr et Souverain Pontife, elle demeure ferme dans votre vérité et jouisse toujours de la sécurité de votre protection."}),
    ("Deus, qui beátum Petrum Cœlestínum ad summi pontificátus ápicem", {
        "es": "Oh Dios, que elevaste al bienaventurado Pedro Celestino a la cumbre del sumo pontificado, y le enseñaste a posponerla a la humildad: concédenos propicio que, a ejemplo suyo, despreciemos todas las cosas del mundo, y merezcamos llegar felizmente a las recompensas prometidas a los humildes.",
        "fr": "Ô Dieu, qui avez élevé le bienheureux Pierre Célestin au faîte du souverain pontificat, et lui avez appris à préférer l’humilité : accordez-nous, dans votre bonté, qu’à son exemple nous méprisions toutes les choses du monde, et méritions de parvenir heureusement aux récompenses promises aux humbles."}),
    ("Præsta, quǽsumus, omnípotens Deus: ut, de percéptis munéribus grátias exhibéntes, intercedénte beáto Petro Cœlestíno", {
        "es": "Te rogamos, ¡oh Dios todopoderoso!, que, dándote gracias por los dones recibidos, obtengamos por la intercesión de tu santo confesor y pontífice Pedro Celestino beneficios aún mayores."}),
    ("Deus, qui corda fidélium Sancti Spíritus illustratióne docuísti", {
        "eng": "O God, You Who have taught the hearts of the faithful by the light of the Holy Spirit, grant us by that same Holy Spirit to know what is right and ever to rejoice in His consolation.",
        "es": "Oh Dios, que instruiste los corazones de los fieles con la luz del Espíritu Santo: concédenos sentir rectamente en el mismo Espíritu; y gozar siempre de su consuelo.",
        "fr": "Ô Dieu, qui avez instruit les cœurs des fidèles par la lumière du Saint-Esprit, donnez-nous par ce même Esprit de trouver en lui le goût de la vérité et de jouir toujours de sa consolation."}),
    ("Sancti Apóstoli tui Bartholomǽi, quǽsumus, Dómine, supplicatióne placátus", {
        "es": "Aplacado, Señor, te rogamos, por la súplica de tu santo Apóstol Bartolomé, concédenos el perdón y los remedios eternos."}),
    ("Deus, qui Unigéniti tui Matrem ab origináli culpa in sua Conceptióne mirabíliter præservásti", {
        "es": "Oh Dios, que en su Concepción preservaste admirablemente de la culpa original a la Madre de tu Unigénito: haz, te rogamos, que, fortalecidos por su intercesión, asistamos con corazón puro a su festividad."}),
    ("Múnera nostra, Dómine, apud tuam cleméntiam immaculátæ Dei Genitrícis comméndet orátio", {
        "es": "Recomiende, Señor, nuestras ofrendas ante tu clemencia la oración de la inmaculada Madre de Dios, a quien preservaste de toda mancha original para que mereciese llegar a ser digna morada de tu Hijo."}),
    ("Concéde, miséricors Deus, fragilitáti nostræ præsídium: ut, qui immaculátæ Conceptiónis", {
        "es": "Concede, Dios misericordioso, tu amparo a nuestra fragilidad: para que los que nos preparamos a la fiesta de la inmaculada Concepción de la Madre de tu Hijo unigénito, nos levantemos de nuestras iniquidades con el auxilio de su intercesión."}),
]

# Lines left in Latin in the app's translations: (how the line begins, the translation).
LATIN_LEFT = {
    "es": [("Annuntiávi justítiam tuam in ecclésia magna", "He anunciado tu justicia en la gran asamblea; mira que no he cerrado mis labios: Señor, tú lo sabes."),
           ("V. Non abscóndi misericórdiam tuam, et veritátem tuam", "V. No he ocultado tu misericordia ni tu verdad a la gran asamblea.")],
    "fr": [("Humiliáte cápita vestra Deo", "Humiliez vos têtes devant Dieu."), ("Allelúja, allelúja", "Alléluia, alléluia."),
           ("Præsta, quǽsumus, omnipotens Deus: ut familia tua per viam", "Faites, nous vous en prions, ô Dieu tout-puissant, que votre famille s’avance dans la voie du salut, et que, suivant les exhortations du bienheureux Jean, le Précurseur, elle parvienne en sûreté à celui qu’il a annoncé, notre Seigneur Jésus-Christ, votre Fils :")],
}

# Words for a man and for a woman in prayers that do not name the saint.
OF_ONE = {
    "eng": [("by his intercession whose", "by her intercession whose"), ("helped by his prayers in memory of whom", "helped by her prayers in memory of whom"),
            ("prayers of him whose", "prayers of her whose"), ("patronage of him whose", "patronage of her whose"), ("prayers of him on whose", "prayers of her on whose"),
            ("feast of him upon whose", "feast of her upon whose")],
    "es": [("de aquel cuya", "de aquella cuya"), ("de aquel en cuya", "de aquella en cuya"), ("de aquel en cuyo", "de aquella en cuyo"), ("de aquel bajo cuyo", "de aquella bajo cuyo")],
    "fr": [("l’intervention du saint dont", "l’intervention de la sainte dont"), ("de celui dont", "de celle dont"), ("de celui en la fête de qui", "de celle en la fête de qui"),
           ("de vos Saints par les mérites desquels", "de vos Saintes par les mérites desquelles"), ("de celui par le patronage duquel", "de celle par le patronage de laquelle")],
}

# Misprints: in the Latin (also where the saint's name is left in the genitive) …
LATIN_SLIPS = [
    (r"quæ; sumus", "quǽsumus"), (r"quǽsumus\. Dómine", "quǽsumus, Dómine"),
    (r"(beátus|sanctus) Hilariónis Abbas", r"\1 Hilárion Abbas"), (r"(beátus|sanctus) Antónii Abbas", r"\1 Antónius Abbas"),
    (r"(beátus|sanctus) Benedícti Abbas", r"\1 Benedíctus Abbas"), (r"per beátum Silvéstri ", "per beátum Silvéstrum "),
    (r"infirmitates salutáre remedium", "infirmitátes salutáre remédium"), (r"\bprævenimus\b", "prævenímus"),
    (r"beáta Sabína Vírgine et Mártyre", "beáta Sabína Mártyre"), (r"\bfuturo\.", "futúro."), (r"\bEcclesia tua\b", "Ecclésia tua"),
    (r"ineffabili providéntia", "ineffábili providéntia"), (r"commendet orátio", "comméndet orátio"), (r"Bartholomæi", "Bartholomǽi"), (r"veneratióne lætari", "veneratióne lætári"),
    # The Pope's name.
    (r"fámulum tuum Leónem", "fámulum tuum N."),
]
# St Martha's Gospel (and the Assumption's before 1950), with its accents.
MARTHA = ("In illo témpore: Intrávit Jesus in quoddam castéllum: et múlier quædam, Martha nómine, excépit illum in domum suam: et huic erat soror "
          "nómine María, quæ étiam sedens secus pedes Dómini, audiébat verbum illíus. Martha autem satagébat circa frequens ministérium: quæ stetit, "
          "et ait: Dómine, non est tibi curæ, quod soror mea relíquit me solam ministráre? dic ergo illi, ut me ádjuvet. Et respóndens, dixit illi "
          "Dóminus: Martha, Martha, sollícita es, et turbáris erga plúrima: porro unum est necessárium. María óptimam partem elégit, quæ non auferétur ab ea.")
# … and in the translations.
SLIPS = {
    "eng": [("Bartholomeus", "Bartholomew"), ("of the Apostle and Evangelistship", "of the Apostleship"), ("she has ladened", "she has laden"),
            ("whether the present world home still holds", "whether the present world still holds"), ("thy servant Leo", "thy servant N."),
            ("eartly", "earthly"), ("Mother of God: who thou", "Mother of God: whom thou")],
    "es": [("Isabel,entre", "Isabel, entre"), ("conmemoración,ayudados", "conmemoración, ayudados"), ("los goces, sempiternos", "los goces sempiternos"),
           ("Virgen Maria", "Virgen María"), ("Alfonso Maria", "Alfonso María"), ("virgen y martir ", "virgen y mártir "), ("obispo y martir ", "obispo y mártir "),
           ("sumo pontifice ", "sumo pontífice "), ("tu siervo León", "tu siervo N.")],
    "fr": [("nus puissions", "nous puissions"), ("celébrons", "célébrons"), ("Silvéstro", "Silvestre"), ("Dieu, vous orné", "Dieu, vous avez orné"), ("de manière à. être", "de manière à être"),
           ("Vore Église", "Votre Église"), ("Voss Saints", "Vos Saints"), ("Eglise", "Église"), ("Evangéliste", "Évangéliste"), ("N...", "N."),
           ("que vous as placé", "que vous avez placé"), ("$Per Dominum.", ""), ("Préservez nous", "Préservez-nous"), ("accordez nous", "accordez-nous")],
}


# Texts of the Masses that had no translation: {language: {(key, part): text}}. The
# canticle of the three young men is the same on the Ember Saturdays ("=" copies it).
FILL = {
    "eng": {
        ("quad1-6", "lesson5_graduale"): "=093-6",
        ("quad1-6", "superpopulum"): "Bow your heads to God.\nMay the blessing desired by Your faithful give them strength, O God; may it keep them from disobeying Your will and grant them ever to rejoice in Your favor.",
    },
    "es": {
        ("quad1-6", "superpopulum"): "Humillad ante Dios vuestras cabezas.\nQue la bendición deseada fortalezca, oh Dios, a tus fieles: que nunca los deje apartarse de tu voluntad, y les conceda alegrarse siempre de tus beneficios.",
        ("093-6", "lesson1_oratio"): "Concédenos, te rogamos, Dios omnipotente, que, ayunando, nos saciemos de tu gracia; y, absteniéndonos, nos hagamos más fuertes que todos nuestros enemigos.",
    },
    "fr": {
        ("quad1-6", "lesson5_graduale"): "=093-6",
        ("adv3-6", "lesson5_graduale"): "=093-6",
        ("02-23o", "secreta"): "=07-24|Jacques, votre Apôtre|Matthias, votre Apôtre",
        ("09-20o", "secreta"): "=07-24|Jacques, votre Apôtre|Matthieu, votre Apôtre et Évangéliste",
        ("12-20o", "secreta"): "=07-24|Jacques, votre Apôtre|Thomas, votre Apôtre",
    },
}
