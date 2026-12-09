# Frontend redesign changelog

The existing application under `Group8_Stage3_Repaired_Source/Group8_Stage3` now has a cream, forest-green and champagne palette, an editorial serif display face and a compact sans-serif staff workspace. Images and fonts load from the application's own static resources.

| Area | Changes |
|---|---|
| Shared layout | Added a responsive navigation and footer, local fonts, visible focus states, status chips and consistent labeled fields. Both customer and staff layouts provide a skip link. |
| Homepage | Created a resort hero, functional reservation search, featured room categories and facilities section. Category links select the existing room-type filter. Booking dates default to tomorrow in Asia/Shanghai when JavaScript is available. |
| Rooms | Replaced the catalogue table with photographic cards rendering the actual room number, capacity, facilities and nightly price. Detail pages show the selected dates, server-derived availability and member rate. |
| Customer booking and account | Redesigned sign-in, registration, booking creation, checkout, receipts, membership and history. The optional special request remains in the booking form and its updates appear on booking details. |
| Staff | Added a distinct sidebar and overview, readable room, booking and request tables, and status chips. Add and Edit load the existing server-rendered form into a native dialog. Removal requires confirmation before submitting the original POST. Direct URLs still open the room form. |
| Mobile | Reflowed navigation, search, cards, forms and summaries. Staff tables scroll inside a labeled, keyboard-focusable region. |

The packaged Java classes, Flyway migrations, application configuration and dependency JARs were compared with the audited pre-redesign build and matched byte for byte. Thymeleaf still generates the real form actions and CSRF tokens. The smoke scripts were updated for dialog interactions, role checks and viewport selection. [Binary comparison](frontend-evidence/backend-comparison.txt)

## References

- The shared customer and manager views informed the page structure. [Spring MVC hotel booking](https://github.com/kayaalpkoker/spring-mvc-hotel-booking)
- The booking form, photo-led room cards and detail sidebar informed the customer layout. [Hotel booking landing page](https://github.com/arnobt78/Hotel-Booking-Landing-Page--React-Frontend)
- The dashboard sidebar, dense tables and confirmation pattern informed the staff layout. [HotelBookingApp-FTS](https://github.com/SewarAslan/HotelBookingApp-FTS)

## Static assets

Five original illustrative photos were made with the built-in ImageGen tool. The selected files were encoded to WebP for local serving and are in [the asset folder](../src/main/resources/META-INF/resources/webjars/group8-resort/). DM Sans and Instrument Serif are served from the same folder, with their OFL license files. The rooms catalogue remains the source for availability, rates and individual amenities. [DM Sans](https://github.com/google/fonts/tree/main/ofl/dmsans) · [Instrument Serif](https://github.com/google/fonts/tree/main/ofl/instrumentserif)

| Asset | ImageGen prompt |
|---|---|
| `hero.webp` | Photorealistic luxury hospitality architectural photography, extremely wide panoramic 2.2:1 website hero crop. An intimate high-end tropical mountain resort at early golden hour. An emerald infinity pool and stone terrace in foreground, understated timber and limestone pavilion with warm lights on the right, layered misty forest hills and lush palms behind. Keep the left third filled with soft dark green shaded foliage and quiet scenery to carry overlay lettering. Natural film grain, refined muted greens, warm stone and cream, editorial travel magazine, realistic architecture. No text, logos, people or watermark. |
| `standard.webp` | Photorealistic hotel editorial interiors photograph, wide 3:2. Standard guest room at a refined tropical mountain retreat, two neatly made twin beds with warm ivory linens, natural oak headboard, cane detailing, soft window light, pale stone and a suggestion of green trees outside. Calm and attainable elegance, realistic proportions. No text, watermark or people. |
| `deluxe.webp` | Photorealistic hospitality editorial room photograph, wide 3:2. A deluxe king room at a tropical forest retreat, crisp cream bed linen, dark timber ceiling, understated woven lamp, wide glass doors open to a private balcony over lush palms. Late afternoon light, forest greens, bronze and sand, natural textures. No text, watermark or people. |
| `family.webp` | Photorealistic hospitality editorial photograph, wide 3:2. Welcoming family room in an upscale tropical mountain resort, foreground lounge with ivory upholstery, light timber, a modest kitchenette and a glimpse of a separate sleeping nook. Natural greenery through tall windows and warm daylight. Consistent cream, warm oak and deep greenery palette. No text, watermark or people. |
| `facilities.webp` | Photorealistic boutique resort travel editorial. Beautiful covered open-air terrace with woven chairs, natural stone and teak, framed by palm fronds and hillside forest in diffused morning light. Modern understated tropical mountain retreat, earthy green and stone tones, elegant and inviting. Wide landscape composition. No people, text, logo or watermark. |

## Remaining presentation considerations

- At narrow widths, use the staff table's horizontal scroll region to reach the action columns.
- When the server rejects a room form submission, the existing full-page form displays the validation message and submitted values.
- Featured room categories and photography are illustrative. Individual rates and availability are resolved through the database-backed search.
- The visual review used desktop Chrome and Edge at mobile-sized viewports.

[Regression results and screenshot index](FRONTEND_REGRESSION.md)

