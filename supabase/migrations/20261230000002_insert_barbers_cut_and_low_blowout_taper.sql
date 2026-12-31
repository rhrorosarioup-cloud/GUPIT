-- Insert Classic Barber's Cut (2x3 / Gupit Binata) and Low Blowout Taper (Patilya-Batok Fade) into public.hairstyles.
insert into public.hairstyles (
    id,
    name,
    face_shapes,
    hair_types,
    length,
    maintenance,
    description,
    styling_tips,
    image_url
)
values
    (
        'barbers-cut',
        'Classic Barber''s Cut (2x3 / Gupit Binata)',
        array['oval', 'round', 'square', 'oblong', 'heart', 'diamond'],
        array['straight', 'wavy'],
        'short',
        'low',
        'Traditional school-safe Filipino haircut ("2x3" / Gupit Binata) with natural scissor-over-comb sides, a tidy 1.5 to 2 inch scissor-trimmed top, and a clean tapered neckline with no skin fade. Barber notes: Ask for a "2x3" or classic barber''s cut with scissor-over-comb sides blended cleanly into the top, strictly no skin fade, natural sideburns, and a clean tapered nape (malinis na batok) compliant with strict school dress codes.',
        'Towel-dry and comb neatly to the side or slightly forward; looks clean with no product, or use a pea-sized dab of water-based pomade or light cream for all-day hold.',
        'https://jstgpaizldqnqjfltohu.supabase.co/storage/v1/object/public/hairstyle-refs/barbers-cut.jpeg'
    ),
    (
        'low-blowout-taper',
        'Low Blowout Taper (Patilya-Batok Fade)',
        array['oval', 'square', 'oblong', 'heart', 'diamond'],
        array['straight', 'wavy'],
        'medium',
        'medium',
        'Keeps full volume and natural density on the top (3 to 4 inches) and upper sides while cleanly fading only the sideburns (patilya) and bottom edge of the nape (batok), ideal for medium-to-thick straight or wavy hair. Barber notes: Ask for a low blowout taper—"patilya at batok lang ang fade" (low taper fade only at the sideburns and bottom nape), keep full bulk and length on the upper sides (huwag bawasan ang gilid sa taas), and point-cut the top for textured lift.',
        'Spritz sea salt spray onto damp hair, blow-dry upward and slightly back for airy blowout volume, and finish with a light touch of matte clay or texture powder to keep upper sides full yet controlled.',
        'https://jstgpaizldqnqjfltohu.supabase.co/storage/v1/object/public/hairstyle-refs/low-blowout-taper.jpeg'
    )
on conflict (id) do nothing;
