from render import *
from ray import grid, view
rows, names = load('blocks.txt')
F = 3
rows, names = add(rows, names, figures('spots.txt'))
G, O, org = grid(rows, names)
E = F + 1.7
view(G, O, org, (0.5, E + 1, 10.0), 180, 22, fov=85, title='Vierung: Radleuchter, Balkone (b) mit Treppen zum Querhaus').save('K_vierung.png')
view(G, O, org, (-30.0, E + 2, -14.0), -90, 12, fov=85, title='Aus dem Westquerhaus: Balkontreppen an den Pfeilern').save('K_querhaus.png')
view(G, O, org, (0.5, F + 6.0, 14.0), 20, 18, fov=80, title='Wendeltreppe im Seitenschiff und Bruecke zur Empore (links)').save('K_wendel.png')
view(G, O, org, (0.5, F + 8.0, -1.0), 180, 30, fov=80, title='Radleuchter von unten').save('K_leuchter.png')
