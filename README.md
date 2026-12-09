# Tailwind

Tailwind is an optimization mod for [Wathe](https://modrinth.com/project/XoU7Lf7D), to bring sodium 0.8 compatibility and many performance improvements.

## Showcase:
<iframe width="560" height="315" src="https://www.youtube-nocookie.com/embed/zwvS_SoCkqg" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share" allowfullscreen></iframe>


## Optimizations:

- Make sodium not rebuild the chunk cache every frame while on the train.
- Replace the default camera shake system with a world shake system to prevent more chunk cache tomfoolery with iris shaders.
- Replace the default snow particle system with a combination of particles and 2d textures rendered alongside the train.

## Fixes:

- Fix the Wathe bug that causes the game to crash when starting the game for the first time.

## Compatibility:
- Wathe - [1.4.1-1.21.1](https://modrinth.com/mod/wathe/version/1.4.1-1.21.1)
- Sodium - [mc1.21.1-0.8.13-fabric](https://modrinth.com/mod/sodium/version/mc1.21.1-0.8.13-fabric) and [mc1.21.1-0.8.14-beta.3-fabric](https://modrinth.com/mod/sodium/version/mc1.21.1-0.8.14-beta.3-fabric)
- Iris shaders - [1.8.14-beta.1+1.21.1-fabric](https://modrinth.com/mod/iris/version/1.8.14-beta.1+1.21.1-fabric)
