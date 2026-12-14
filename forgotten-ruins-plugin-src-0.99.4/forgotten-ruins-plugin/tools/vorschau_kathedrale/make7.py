from render import *
from ray import grid, view
rows, names = load('blocks.txt')
F = 3
rows, names = add(rows, names, figures('spots.txt'))
G, O, org = grid(rows, names)
view(G, O, org, (24.0, F + 6, -14.0), 90, -8, fov=85, title='Aus dem Ostquerhaus: links Nord-Balkon (gespiegelt), rechts Sued-Balkon (dein Umbau)').save('M_balkone.png')
