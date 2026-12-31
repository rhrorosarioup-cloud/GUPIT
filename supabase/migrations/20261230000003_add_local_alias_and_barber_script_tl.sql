-- Add Filipino barbershop local_alias and Taglish barber_script_tl columns to public.hairstyles,
-- upsert barbers-cut and low-blowout-taper with clean canonical names, and populate all 20 catalog rows.

alter table public.hairstyles
    add column if not exists local_alias text not null default '',
    add column if not exists barber_script_tl text not null default '';

insert into public.hairstyles (
    id,
    name,
    face_shapes,
    hair_types,
    length,
    maintenance,
    description,
    styling_tips,
    image_url,
    local_alias,
    barber_script_tl
)
values
    (
        'barbers-cut',
        'Classic Barber''s Cut',
        array['oval', 'round', 'square', 'oblong', 'heart', 'diamond'],
        array['straight', 'wavy'],
        'short',
        'low',
        'Traditional school-safe cut with natural scissor-over-comb sides, a tidy 1.5 to 2 inch scissor-trimmed top, and a clean tapered neckline with no skin fade.',
        'Towel-dry and comb neatly to the side or slightly forward; looks clean with no product, or use a pea-sized dab of water-based pomade or light cream for all-day hold.',
        'https://jstgpaizldqnqjfltohu.supabase.co/storage/v1/object/public/hairstyle-refs/barbers-cut.jpeg',
        '2x3 / Gupit Binata / School Cut',
        'Boss, classic barber''s cut / 2x3 lang po pang-school. Gunting at suklay (scissor-over-comb) lang sa gilid, walang skin fade o zero. Malinis at natural lang yung batok at patilya, tapos trim ng konti sa taas para madaling suklayin.'
    ),
    (
        'low-blowout-taper',
        'Low Blowout Taper',
        array['oval', 'square', 'oblong', 'heart', 'diamond'],
        array['straight', 'wavy'],
        'medium',
        'medium',
        'Keeps full volume and natural density on the top (3 to 4 inches) and upper sides while cleanly fading only the sideburns and bottom edge of the nape, ideal for medium-to-thick straight or wavy hair.',
        'Spritz sea salt spray onto damp hair, blow-dry upward and slightly back for airy blowout volume, and finish with a light touch of matte clay or texture powder to keep upper sides full yet controlled.',
        'https://jstgpaizldqnqjfltohu.supabase.co/storage/v1/object/public/hairstyle-refs/low-blowout-taper.jpeg',
        'Patilya-Batok Fade / Blowout Taper',
        'Boss, low blowout taper—patilya at dulo lang ng batok ang i-fade pababa sa #0.5 o skin. Huwag bawasan yung kapal at haba sa upper sides para buo pa rin yung volume, tapos point-cut lang ng konti sa taas para may texture.'
    )
on conflict (id) do update set
    name = excluded.name,
    face_shapes = excluded.face_shapes,
    hair_types = excluded.hair_types,
    length = excluded.length,
    maintenance = excluded.maintenance,
    description = excluded.description,
    styling_tips = excluded.styling_tips,
    image_url = excluded.image_url,
    local_alias = excluded.local_alias,
    barber_script_tl = excluded.barber_script_tl;

update public.hairstyles as h
set
    local_alias = v.local_alias,
    barber_script_tl = v.barber_script_tl
from (
    values
        (
            'textured-crop',
            'French Crop / Textured Bangs',
            'Boss, textured French crop: mid taper o mid fade (#1.5 pababa sa #0.5) sa gilid, tapos mag-iwan ng 1.5 to 2 inches sa taas na point-cut para textured. Maikli at medyo choppy lang yung bangs sa harap.'
        ),
        (
            'buzz-cut-mid-fade',
            'Semi-Kalbo / Buzz Fade',
            'Boss, buzz cut with mid fade: #2 o #3 lang pantay sa taas, tapos mid drop skin fade sa gilid at batok. Pa-sharp na rin yung lineup sa noo at gilid pero natural lang.'
        ),
        (
            'classic-crew-cut',
            'Army Cut / Crew Cut',
            'Boss, classic crew cut: #1.5 to #2 sa gilid na malinis ang blend pataas, tapos gunting na 1 to 1.5 inches sa harap na unti-unting umiikli papuntang bunbunan.'
        ),
        (
            'ivy-league',
            'Clean Cut / Preppy Side Sweep',
            'Boss, Ivy League taper: mag-iwan ng mga 2 inches sa harap para pwedeng i-side sweep, tapos scissor-over-comb lang sa gilid na natural ang patilya at malinis ang batok.'
        ),
        (
            'high-top-taper',
            'High-Top Fade / Box Taper',
            'Boss, rounded high-top taper: iwan ng 2 to 3 inches na mataas yung kulot sa taas tapos medyo rounded yung kanto, at malinis na temple at nape taper sa patilya at batok.'
        ),
        (
            'tapered-afro',
            'Low Taper Afro / Kulot Taper',
            'Boss, low tapered afro: i-shape lang ng pantay at compact yung afro sa taas para buo yung volume, tapos #1 pababa sa #0 na taper lang sa patilya at batok na may malinis na lineup.'
        ),
        (
            'textured-quiff',
            'Brush-Up / Modern Quiff',
            'Boss, textured quiff o brush-up: #1.5 low-to-mid taper fade sa gilid, tapos mag-iwan ng 3 to 4 inches sa harap na layered at umiikli ng konti sa bunbunan para madaling itayo.'
        ),
        (
            'modern-pompadour',
            'Slick Back Brush-Up / Pompadour',
            'Boss, modern pompadour: tight #1 mid fade sa gilid na malinis ang contour, tapos mag-iwan ng 4 to 5 inches sa taas at harap para mataas at swabe pag na-brush back.'
        ),
        (
            'side-part-taper',
            'Hati sa Gilid / Executive Cut',
            'Boss, classic side-part taper: #2 taper lang sa gilid na scissor-over-comb ang blend, tapos 3 to 3.5 inches sa taas na nakaayon sa natural kong hati.'
        ),
        (
            'curly-taper-fade',
            'Kulot Top with Low Taper',
            'Boss, low taper fade lang sa patilya at batok para hindi sumabog yung gilid, tapos bawasan lang ng konting kapal (debulk) yung 3 to 4 inches na kulot sa taas.'
        ),
        (
            'burst-fade-mullet',
            'Burst Fade Mullet / Modern Mullet',
            'Boss, burst fade mullet: pa-kurba na skin burst fade paikot lang sa tenga, choppy layers ng mga 3 inches sa taas, tapos iwan yung haba at texture sa batok.'
        ),
        (
            'textured-fringe-drop-fade',
            'Drop Fade with Bangs / Fringe',
            'Boss, drop fade (#1 pababa sa likod ng tenga) tapos 3 inches na choppy layers sa taas na naka-bagsak paharap yung bangs hanggang malapit sa kilay.'
        ),
        (
            'two-block-cut',
            'Two-Block / Korean Cut',
            'Boss, Korean two-block: #2 o #3 lang sa ilalim na gilid at tapered batok, tapos iwan na mahaba (3.5 to 4.5 inches) at layered yung taas para bumagsak na parang kurtina sa gilid.'
        ),
        (
            'layered-curtains',
            'Curtains / Hati sa Gitna',
            'Boss, medium layered curtains: scissor-tapered lang yung gilid para malinis pag nilagay sa likod ng tenga, tapos iwan ng 4 to 5 inches na layered yung taas pang-center o off-center part.'
        ),
        (
            'twist-out-drop-fade',
            'Sponge Twist with Drop Fade',
            'Boss, #0.5 drop fade na pa-kurba sa likod ng tenga na may malinis na lineup, tapos iwan ng 3.5 to 4.5 inches sa taas at i-shape lang nang pantay para sa sponge twists.'
        ),
        (
            'bro-flow',
            'Long Push-Back / Surf Flow',
            'Boss, layered bro flow: gunting lang lahat para bawasan ng konting bigat, iwan ng 5 to 7 inches na layered para pwedeng i-push back, at malinis pero natural na patilya at batok.'
        ),
        (
            'long-layered-shag',
            'Wolf Cut / Long Shag',
            'Boss, long textured shag: point-cut o razor layers sa 6 to 8 inches na haba na may textured bangs sa harap para magaan at may natural na bagsak sa gilid ng panga.'
        ),
        (
            'freeform-tapered-locs',
            'Tapered Locs / Dreadlocks Taper',
            'Boss, clean #1 temple and nape taper fade lang sa patilya, tenga, at batok para malinis ang hairline; huwag gagalawin yung haba ng locs sa taas.'
        ),
        (
            'barbers-cut',
            '2x3 / Gupit Binata / School Cut',
            'Boss, classic barber''s cut / 2x3 lang po pang-school. Gunting at suklay (scissor-over-comb) lang sa gilid, walang skin fade o zero. Malinis at natural lang yung batok at patilya, tapos trim ng konti sa taas para madaling suklayin.'
        ),
        (
            'low-blowout-taper',
            'Patilya-Batok Fade / Blowout Taper',
            'Boss, low blowout taper—patilya at dulo lang ng batok ang i-fade pababa sa #0.5 o skin. Huwag bawasan yung kapal at haba sa upper sides para buo pa rin yung volume, tapos point-cut lang ng konti sa taas para may texture.'
        )
) as v(id, local_alias, barber_script_tl)
where h.id = v.id;
