from render import *
from ray import grid, view
rows, names = load('blocks.txt')
F = 3
rows, names = add(rows, names, figures('spots.txt'))
G, O, org = grid(rows, names)
view(G, O, org, (28.0, F + 10, -16.0), 52, -18, fov=70, title='Balkontreppe um den Vierungspfeiler (Suedost)').save('L_treppe.png')
