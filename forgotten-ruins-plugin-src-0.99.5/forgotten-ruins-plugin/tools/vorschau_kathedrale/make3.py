from render import *
from ray import grid, view
rows, names = load('blocks.txt')
F = 3
rows, names = add(rows, names, figures('spots.txt'))
G, O, org = grid(rows, names)
E = F + 1.7
view(G, O, org, (0.5, E + 1, 14.0), 180, 14, fov=80, title='Aus dem Langhaus zur Vierung: 4 Eckbalkone an den Vierungspfeilern (orange = Uriel)').save('F_vierung.png')
view(G, O, org, (0.5, E, -20.0), 0, 18, fov=85, title='Aus der Vierung zur Empore: Leuchter im Mittelschiff hoeher, keiner vor der Empore').save('G_zur_empore.png')
view(G, O, org, (7.0, F + 12.6, -5.8), 10, -10, fov=80, title='Blick vom Eckbalkon (Uriel-Augenhoehe) ins Langhaus und zur Empore').save('H_vom_balkon.png')
view(G, O, org, (-30.0, E + 1, -14.0), -90, 14, fov=85, title='Aus dem Westquerhaus: Balkone an beiden Ecken sichtbar').save('I_querhaus.png')
