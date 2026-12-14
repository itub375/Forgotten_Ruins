import numpy as np
from render import *
from ray import grid, view
rows, names = load('blocks.txt')
F = 3
rows, names = add(rows, names, figures('spots.txt'))
G, O, org = grid(rows, names)
E = F + 1.7
view(G, O, org, (0.5, E + 1.5, -6.0), 0, 14, fov=88, title='Von der Vierung Richtung Portal: Baenke, Balkone, Chor-Empore mit Orgel').save('A_zur_empore.png')
view(G, O, org, (0.5, E, 31.0), 180, 6, title='Vom Eingang zum Altar: Langhaus, Balkone, offene Vierung (kein Lettner), Chor').save('B_zum_altar.png')
view(G, O, org, (3.5, F + 1.7, 11.0), 55, 24, fov=75, title='Balkon auf der Westseite (z = 16): runde Kanzel, 2 Uriel-Plaetze (orange)').save('C_balkone.png')
view(G, O, org, (3.5, F + 11.0, 16.0), 8, 18, fov=70, title='Chor-Empore: 2 Reihen x 4 Gabriel-Engel (blau), Orgel dahinter').save('D_empore_nah.png')
view(G, O, org, (-33.0, E + 1, -14.0), -90, 6, fov=85, title='Aus dem Westquerhaus: Vierung ohne Chorschranken, alles ein Raum').save('E_querhaus.png')
print('ok')
