"""The last Gospel before 1955, when it is not the Prologue of St John.

Used by build_commemorations.py. The law is title IX of the "Additiones et
Variationes in Rubricis Missalis" (De Evangelio in fine Missæ):

1. "In qualibet Missa in qua facta fuerit Commemoratio de Dominica, licet
   anticipata, vel, etiam quoad Officium, reposita, de Feria Quadragesimæ a die
   Cinerum inclusive, Temporis Passionis, Quatuor Temporum, et II Rogationum, de
   Vigilia qualibet, de die Octava Epiphaniæ, aut de die infra Octavam
   privilegiatam I ordinis, semper legitur Evangelium Dominicæ, Feriæ, Vigiliæ,
   aut Octavæ in fine, dummodo hoc (etsi tantum a principio) non sit idem
   Evangelium quod lectum fuerit in Missa."
2. "Si autem Feria et Vigilia, vel duæ Vigiliæ simul occurrant, de ea dicitur
   Evangelium de qua primo facta est Commemoratio. In Vigilia tamen Nativitatis
   Domini, si ipsa in Dominicam incidat, et in Dominica quæ a die 2 ad 4 Januarii
   inclusive occurrat, non legitur Evangelium Dominicæ in fine."
3. "Denique, si nullum Dominicæ, Feriæ, Vigiliæ, aut alicujus ex Octavis supra
   recensitis Evangelium in fine Missæ fuerit legendum, dicitur ultimum pariter
   Evangelium Missæ sive Officii primo loco inter cetera, quæ Evangelium stricte
   proprium (et non appropriatum, vel ex aliquo Communi assignatum, vel per
   Octavam e Festo repetitum) habeant, commemorati."

Since 1955 the last Gospel is always St John's (Cum nostra hac ætate V, 9).
"""
import datetime
import re
from collections import OrderedDict

# Commemorated offices whose Gospel is not that of the day of the same name:
# the name in the list of commemorations -> the Mass in which the app has it.
SUNDAYS = {"Dominica infra Octavam Epiphaniæ": "epi1-0a", "Dominica I post Pentecosten": "pent01-0a"}
FERIAS = {"quad5-5": "quad5-5feria"}  # the Friday of the Seven Sorrows
VIGILS = {
    "In Vigilia Epiphaniæ": "01-05",
    "In Vigilia S. Matthiæ Apostoli": "02-23o",
    "In Vigilia Ascensionis": "pasc5-3",
    "In Vigilia S. Joannis Baptistæ": "06-23",
    "In Vigilia Ss. Petri et Pauli Apostolorum": "06-28r",
    "In Vigilia S. Laurentii Mart.": "08-09t",
    "In Vigilia S. Bartholomæi Apostoli": "02-23o",   # the Common of the vigils of Apostles
    "In Vigilia S. Matthæi Apostoli": "09-20o",
    "In Vigilia Conceptionis Immaculatæ": "09-08",    # Liber generatiónis
    "In Vigilia S. Thomæ Apostoli": "12-20o",
}
# The feasts with a strictly proper Gospel: one that speaks of the mystery or
# person honoured (S.R.C. 4369; J. O'Connell, The Celebration of Mass, 1940,
# p. 208): Our Lord, Our Lady, the Angels, St John the Baptist, St Joseph, the
# Twelve, and the Holy Innocents, St Mary Magdalene and St Martha. Not St Paul,
# St Barnabas, the Evangelists, nor a Gospel chosen as fitting or from a Common.
STRICTLY_PROPER = {
    "Cathedræ S. Petri Romæ": "01-18",
    "In Apparitione Beatæ Mariæ Virginis": "02-11",
    "In Cathedra S. Petri Apostoli Antiochiæ": "02-22",
    "S. Gabrielis Archangeli": "03-24",
    "Septem Dolorum Beatæ Mariæ Virginis": "quad5-5",
    "S. Joannis Apostoli ante Portam Latinam": "05-06",
    "In Apparitione S. Michaëlis Archangeli": "05-08",
    "In Octava Ss. Apostolorum Petri et Pauli": "07-06",
    "Beatæ Mariæ Virginis de Monte Carmelo": "07-16",
    "S. Mariæ Magdalenæ Pœnitentis": "07-22",
    "S. Marthæ Virginis": "07-29",
    "S. Petri ad Vincula": "08-01",
    "S. Mariæ ad Nives": "08-05",
    "In Decollatione S. Joannis Baptistæ": "08-29",
    "S. Nominis Beatæ Mariæ Virginis": "09-12",
    "Beatæ Mariæ Virginis de Mercede": "09-24",
    "S. Raphaëlis Archangeli": "10-24",
    "In Presentatione Beatæ Mariæ Virginis": "11-21",
}
# Within the octave of SS. Peter and Paul its own Gospel (Ecce, nos relíquimus)
# is the last one on the first day the octave is commemorated only (S.R.C. 4372).
APOSTLES_OCTAVE = (re.compile(r"infra Octavam Ss\. Apostolorum"), "07-04oct")
GREATER_FERIA = re.compile(r"^(Feria|Sabbato)\b.*(Quadrages|post Cineres|Passionis|Quatt?uor Temporum)")


def start(ref):
    """Book and first verse: two Gospels that begin alike."""
    return re.sub(r"[-–].*", "", ref)


def last_gospels(days, name, ordo, masses, resumed=()):
    """{date: (prayer id, Mass key)} for the days on which another Gospel takes
    the Prologue's place. days: {date: [signed ids]}; name(id): its Latin name;
    resumed: the weekdays that commemorate a Sunday whose Mass, but not its Office,
    is taken up again, which has no Gospel at the end."""
    out, octave = OrderedDict(), set()
    for date, ids in days.items():
        day = datetime.date.fromisoformat(date)
        entry = ordo[date]
        own = masses.get(entry["winnerKey"], {}).get("evangelium")
        first, then = [], []
        for x in ids:
            x = x.lstrip("&|?")
            n = name(x)
            if n.startswith("Dominica") and date in resumed:
                continue
            if n.startswith("Dominica"):
                if entry["winnerKey"].startswith("12-24") or (day.month == 1 and 2 <= day.day <= 4):
                    continue
                first.append((x, SUNDAYS.get(n, entry["temporal"])))
            elif GREATER_FERIA.match(n):
                first.append((x, FERIAS.get(entry["temporal"], entry["temporal"])))
            elif n == "In Rogationibus":
                if day.weekday() == 0:
                    first.append((x, "pasc5-1"))
            elif n.startswith("In Vigilia"):
                first.append((x, VIGILS[n]))
            elif n in STRICTLY_PROPER:
                then.append((x, STRICTLY_PROPER[n]))
            elif APOSTLES_OCTAVE[0].search(n) and day.year not in octave:
                octave.add(day.year)
                then.append((x, APOSTLES_OCTAVE[1]))
        for x, key in first + then:
            if not own or start(masses[key]["evangelium"]["ref"]) != start(own["ref"]):
                out[date] = (x, key)
                break
    return out
