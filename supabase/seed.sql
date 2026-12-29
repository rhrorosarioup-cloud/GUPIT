-- Seed 18 barber-ready hairstyles covering all 7 face shapes, 4 hair types, 3 lengths, and 3 maintenance levels.
insert into public.hairstyles (
    id,
    name,
    face_shapes,
    hair_types,
    length,
    maintenance,
    description,
    styling_tips
)
values
    (
        'textured-crop',
        'Textured French Crop',
        array['oval', 'round', 'square', 'diamond'],
        array['straight', 'wavy', 'curly'],
        'short',
        'low',
        'Point-cut 1.5 to 2 inch top with natural forward texture, paired with a clean #1.5 to #0.5 mid skin or taper fade and a blunt or lightly chipped fringe.',
        'Work a pea-sized amount of matte clay into towel-dried hair and push forward with fingers for effortless separation.'
    ),
    (
        'buzz-cut-mid-fade',
        'Buzz Cut with Mid Fade',
        array['oval', 'square', 'diamond'],
        array['straight', 'wavy', 'curly', 'coily'],
        'short',
        'low',
        'Uniform #2 or #3 guard on top blended cleanly into a mid drop skin fade with a crisp hairline edge-up around the temples and forehead.',
        'Apply a lightweight scalp moisturizer daily and schedule a quick fade touch-up every 2 to 3 weeks.'
    ),
    (
        'classic-crew-cut',
        'Classic Crew Cut',
        array['oval', 'round', 'square', 'oblong'],
        array['straight', 'wavy'],
        'short',
        'low',
        'Scissor-tapered 1 to 1.5 inches at the front graduating shorter toward the crown, cleanly blended into #1.5 to #2 sides for balanced structure.',
        'Use a light matte paste on slightly damp hair to lift the front hairline slightly without stiffness.'
    ),
    (
        'ivy-league',
        'Ivy League Taper',
        array['oval', 'square', 'oblong', 'heart'],
        array['straight', 'wavy'],
        'short',
        'medium',
        'Scissor-cut 2 inches at the front for a subtle side sweep, tapering smoothly into scissor-over-comb sides with natural sideburns and neckline.',
        'Comb into a soft side part while damp and finish with low-shine cream for a neat, tailored silhouette.'
    ),
    (
        'high-top-taper',
        'Rounded High-Top Taper',
        array['oval', 'round', 'triangle'],
        array['curly', 'coily'],
        'short',
        'medium',
        'Structured 2 to 3 inch vertical curl box on top with softly rounded corners and a sharp temple and nape taper fade.',
        'Hydrate with leave-in conditioner and define texture using a curl sponge in light circular motions.'
    ),
    (
        'tapered-afro',
        'Low Tapered Afro',
        array['oval', 'square', 'diamond', 'heart'],
        array['coily', 'curly'],
        'short',
        'low',
        'Freehand-shaped compact crown preserving natural coil volume, anchored by a clean #1 to #0 temple and nape taper with sharp linework.',
        'Mist with water and seal with a light curl butter each morning before picking gently at the roots.'
    ),
    (
        'textured-quiff',
        'Textured Quiff',
        array['oval', 'round', 'heart', 'triangle'],
        array['straight', 'wavy'],
        'medium',
        'medium',
        '3 to 4 inches of layered length at the front tapering down to 2 inches at the crown, paired with a #1.5 low-to-mid taper fade for vertical lift.',
        'Blow-dry upward at the front using a round or vent brush, then lock in volume with sea salt spray and matte clay.'
    ),
    (
        'modern-pompadour',
        'Modern Pompadour',
        array['oval', 'round', 'square', 'diamond'],
        array['straight', 'wavy'],
        'medium',
        'high',
        '4 to 5 inches of sculpted length swept up and back from the forehead, contrasted with a tight #1 mid fade and cleanly defined side contour.',
        'Pre-style with volumizing mousse and blow-dry back; finish with water-based pomade for hold and controlled sheen.'
    ),
    (
        'side-part-taper',
        'Classic Side-Part Taper',
        array['oval', 'square', 'oblong', 'heart'],
        array['straight', 'wavy'],
        'medium',
        'medium',
        '3 to 3.5 inches on top proportioned for a natural side part, seamlessly connected via scissor-over-comb blending into a #2 tapered outline.',
        'Part while damp along your natural cowlick and smooth with medium-hold styling cream and a fine-tooth comb.'
    ),
    (
        'curly-taper-fade',
        'Curly Top with Low Taper Fade',
        array['oval', 'round', 'diamond', 'triangle'],
        array['curly', 'coily'],
        'medium',
        'medium',
        '3 to 4 inches of debulked curls on top to reduce side puffiness, paired with a clean low temple and nape taper that preserves side weight.',
        'Scrunch curl-defining cream into soaking-wet hair and air-dry or diffuse on low heat to prevent frizz.'
    ),
    (
        'burst-fade-mullet',
        'Modern Burst-Fade Mullet',
        array['oval', 'diamond', 'heart', 'triangle'],
        array['wavy', 'curly', 'coily'],
        'medium',
        'medium',
        'Semicircular skin burst fade around the ears flowing into choppy 3-inch top layers and textured length down the nape.',
        'Apply curl cream or sea salt spray to damp hair and scrunch the crown and back for natural movement.'
    ),
    (
        'textured-fringe-drop-fade',
        'Textured Fringe with Drop Fade',
        array['oblong', 'heart', 'diamond', 'triangle'],
        array['straight', 'wavy', 'curly'],
        'medium',
        'medium',
        '3 inches of internal choppy layering pushed forward into a brow-skimming textured fringe, balanced by a curved #1 drop fade behind the ear.',
        'Spritz sea salt spray onto damp hair, scrunch lightly, and let air-dry to soften forehead proportions.'
    ),
    (
        'two-block-cut',
        'Korean Two-Block Cut',
        array['oval', 'oblong', 'heart', 'diamond'],
        array['straight', 'wavy'],
        'medium',
        'low',
        'Disconnected 3.5 to 4.5 inch layered crown and temple curtain draping softly over neatly trimmed #2 to #3 lower sides and tapered nape.',
        'Rough-dry forward and split slightly at the center or off-center with a drop of lightweight styling balm.'
    ),
    (
        'layered-curtains',
        'Medium Layered Curtains',
        array['oval', 'square', 'oblong', 'diamond', 'heart'],
        array['straight', 'wavy'],
        'medium',
        'medium',
        '4 to 5 inches of cheekbone-grazing layers parted down the center or slightly off-center with scissor-tapered sides for clean tucking.',
        'Apply light styling lotion to damp hair, tuck behind the ears briefly as it dries, and avoid heavy waxes.'
    ),
    (
        'twist-out-drop-fade',
        'Sponge Twist-Out with Drop Fade',
        array['oval', 'round', 'square', 'triangle'],
        array['coily', 'curly'],
        'medium',
        'high',
        '3.5 to 4.5 inches of defined coils shaped into uniform twists on top, paired with a curved #0.5 drop fade and sharp lineup.',
        'Sleep with a satin bonnet or durag, and refresh twists every few days with curl-enhancing gel and light oil.'
    ),
    (
        'bro-flow',
        'Layered Bro Flow',
        array['oval', 'square', 'diamond', 'triangle'],
        array['wavy', 'curly'],
        'long',
        'low',
        '5 to 7 inches of long scissor-layered hair swept effortlessly back off the face with tapered sideburns and a natural neckline.',
        'Work a small amount of leave-in conditioner or light cream through damp hair and push back with fingers while air-drying.'
    ),
    (
        'long-layered-shag',
        'Long Textured Shag',
        array['oblong', 'heart', 'diamond', 'triangle'],
        array['wavy', 'curly'],
        'long',
        'medium',
        '6 to 8 inches of face-framing razor or point-cut layers with textured bangs to add width around the jawline and cheekbones.',
        'Scrunch lightweight mousse or curl milk into damp lengths and air-dry for lived-in movement without bulk.'
    ),
    (
        'freeform-tapered-locs',
        'Tapered Medium-Long Locs',
        array['oval', 'square', 'oblong', 'diamond'],
        array['coily', 'curly'],
        'long',
        'low',
        '6+ inches of neat medium-grid locs framed by a clean #1 temple and nape taper fade so the hairline stays crisp as length grows.',
        'Mist lightly with rosewater and jojoba oil twice a week, and tie back loosely during workouts or sleep.'
    )
on conflict (id) do update set
    name = excluded.name,
    face_shapes = excluded.face_shapes,
    hair_types = excluded.hair_types,
    length = excluded.length,
    maintenance = excluded.maintenance,
    description = excluded.description,
    styling_tips = excluded.styling_tips;
